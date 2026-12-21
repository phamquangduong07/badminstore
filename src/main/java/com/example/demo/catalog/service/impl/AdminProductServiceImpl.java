package com.example.demo.catalog.service.impl;

import com.example.demo.catalog.dto.BulkPriceForm;
import com.example.demo.catalog.dto.VariantBulkForm;
import com.example.demo.catalog.dto.ProductForm;
import com.example.demo.catalog.dto.ProductRow;
import com.example.demo.catalog.dto.ProductSaleForm;
import com.example.demo.catalog.dto.ProductSaleResult;
import com.example.demo.catalog.dto.VariantForm;
import com.example.demo.catalog.entity.*;
import com.example.demo.catalog.enums.BulkPriceMode;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.enums.VariantStatus;
import com.example.demo.common.exception.BusinessException;
import com.example.demo.common.exception.NotFoundException;
import com.example.demo.catalog.repository.BrandRepository;
import com.example.demo.catalog.repository.CategoryRepository;
import com.example.demo.cart.repository.CartItemRepository;
import com.example.demo.order.repository.OrderItemRepository;
import com.example.demo.catalog.repository.ProductImageRepository;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.catalog.repository.FrameMaterialRepository;
import com.example.demo.catalog.repository.ShaftMaterialRepository;
import com.example.demo.common.util.ColorNames;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.catalog.service.AdminProductService;
import com.example.demo.catalog.service.FileStorageService;

/**
 * Quản trị danh mục bán hàng: sản phẩm, biến thể (giá + tồn kho) và bộ ảnh.
 *
 * Nguyên tắc:
 * – xoá sản phẩm là XOÁ MỀM (is_deleted = 1) để không phá dữ liệu đơn hàng cũ;
 * – biến thể đã xuất hiện trong đơn hàng thì KHÔNG cho xoá, chỉ được "ngừng bán";
 * – mọi luật của BadStore.sql (CK/UQ) đều được kiểm tra trước và báo lỗi tiếng Việt dễ hiểu;
 * – ảnh upload đi qua FileStorageService (giới hạn 5 MB, kiểm tra MIME + đổi tên file).
 */
@Service
@RequiredArgsConstructor
public class AdminProductServiceImpl implements AdminProductService {

    private static final Set<String> WEIGHT_CLASSES = Set.of("2U", "3U", "4U", "5U");
    private static final Set<String> GRIP_SIZES = Set.of("G3", "G4", "G5", "G6");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final BigDecimal MAX_DISCOUNT_PERCENT = BigDecimal.valueOf(90);
    private static final int MAX_BULK_VARIANTS = 40;
    private static final int MAX_SALE_PRODUCTS = 200;
    private static final BigDecimal MAX_VARIANT_PRICE = new BigDecimal("100000000");
    private static final int MAX_VARIANT_STOCK = 100_000;

    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ProductImageRepository productImageRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final ShaftMaterialRepository shaftMaterialRepository;
    private final FrameMaterialRepository frameMaterialRepository;
    private final FileStorageService fileStorageService;

    // ==================== SẢN PHẨM ====================

    /** Danh sách sản phẩm cho admin: chỉ 3 truy vấn cho cả trang (sản phẩm, biến thể, ảnh). */
    @Override
    @Transactional(readOnly = true)
    public Page<ProductRow> search(String keyword, Integer brandId, Integer categoryId, ProductStatus status,
                                   int pageNumber) {
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Product> products = productRepository.searchForAdmin(status, brandId, categoryId, normalizedKeyword,
                PageRequest.of(Math.max(0, pageNumber - 1), PAGE_SIZE));

        List<Integer> productIds = products.getContent().stream().map(Product::getId).toList();

        Map<Integer, List<ProductVariant>> variantsByProduct = productIds.isEmpty() ? Map.of()
                : productVariantRepository.findByProductIdIn(productIds).stream()
                .collect(Collectors.groupingBy(variant -> variant.getProduct().getId()));

        Map<Integer, String> thumbnails = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (ProductImage image : productImageRepository
                    .findByProductIdInOrderByPrimaryImageDescSortOrderAscIdAsc(productIds)) {
                thumbnails.putIfAbsent(image.getProduct().getId(), image.getImageUrl());
            }
        }

        return products.map(product -> toRow(product,
                variantsByProduct.getOrDefault(product.getId(), List.of()),
                thumbnails.get(product.getId())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Brand> brands() {
        return brandRepository.findByDeletedFalseOrderByNameAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> categories() {
        return categoryRepository.findByDeletedFalseOrderByNameAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShaftMaterial> shaftMaterials() {
        return shaftMaterialRepository.findByDeletedFalseOrderBySortOrderAscNameAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FrameMaterial> frameMaterials() {
        return frameMaterialRepository.findByDeletedFalseOrderBySortOrderAscNameAsc();
    }

    @Override
    public List<WeightClass> weightClassOptions(String currentCode) {
        return List.of();
    }

    /** Sản phẩm cho khu quản trị: fetch join sẵn hãng + loại (open-in-view = false). */
    @Override
    @Transactional(readOnly = true)
    public Product requireProduct(Integer id) {
        return productRepository.findDetailById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm cần xử lý."));
    }

    /** Thêm sản phẩm mới: mã tự viết hoa, không trùng (khớp UX_products_code). */
    @Override
    @Transactional
    public Product createProduct(ProductForm form) {
        String code = normalizeCode(form.getProductCode());
        if (productRepository.existsByProductCodeAndDeletedFalse(code)) {
            throw new BusinessException("Mã sản phẩm \"" + code + "\" đã tồn tại, bạn đặt mã khác nhé.");
        }
        Product product = new Product();
        product.setProductCode(code);
        product.setDeleted(false);
        applyProductForm(product, form);
        return productRepository.save(product);
    }

    @Override
    @Transactional
    public Product updateProduct(Integer id, ProductForm form) {
        Product product = requireProduct(id);
        String code = normalizeCode(form.getProductCode());
        if (!code.equals(product.getProductCode())
                && productRepository.existsByProductCodeAndIdNotAndDeletedFalse(code, id)) {
            throw new BusinessException("Mã sản phẩm \"" + code + "\" đã bị dùng bởi sản phẩm khác.");
        }
        product.setProductCode(code);
        applyProductForm(product, form);
        return productRepository.save(product);
    }

    /** Bật/ẩn sản phẩm: ACTIVE ⇄ HIDDEN (khách chỉ thấy ACTIVE). */
    @Override
    @Transactional
    public Product toggleProductStatus(Integer id) {
        Product product = requireProduct(id);
        product.setStatus(product.getStatus() == ProductStatus.ACTIVE ? ProductStatus.HIDDEN : ProductStatus.ACTIVE);
        return productRepository.save(product);
    }

    /** Xoá mềm: đặt is_deleted = 1, mọi truy vấn khách/admin khác đều lọc theo cờ này. */
    @Override
    @Transactional
    public Product softDeleteProduct(Integer id) {
        Product product = requireProduct(id);
        product.setDeleted(true);
        return productRepository.save(product);
    }

    // ==================== BIẾN THỂ ====================

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariant> variantsOf(Integer productId) {
        requireProduct(productId);
        return productVariantRepository.findByProductIdOrderByColorAscWeightClassAscGripSizeAsc(productId);
    }

    /** Biến thể phải thuộc đúng sản phẩm đang mở – chặn sửa chéo sản phẩm qua URL. */
    @Override
    @Transactional(readOnly = true)
    public ProductVariant requireVariantOf(Integer productId, Integer variantId) {
        return requireVariant(productId, variantId);
    }

    @Override
    @Transactional
    public ProductVariant createVariant(Integer productId, VariantForm form) {
        // Cần sản phẩm TRƯỚC để sinh mã nội bộ từ mã sản phẩm khi admin không nhập.
        Product product = requireProduct(productId);
        ProductVariant variant = new ProductVariant();
        variant.setSku(resolveNewSku(form.getSku(), product, Set.of()));
        applyVariantForm(variant, form);
        variant.setProduct(product);
        requireFreeSku(variant);
        requireFreeCombination(variant, false);
        // Chỉ lưu file sau khi mọi kiểm tra hợp lệ để tránh file rác khi form sai.
        applyVariantImage(variant, form, null);
        return productVariantRepository.save(variant);
    }

    @Override
    @Transactional
    public ProductVariant updateVariant(Integer productId, Integer variantId, VariantForm form) {
        ProductVariant variant = requireVariant(productId, variantId);
        String oldImageUrl = variant.getImageUrl();
        // Mã nội bộ không đổi khi sửa: ô ẩn có thể trống, giữ mã cũ để không phá khoá ngoại.
        variant.setSku(form.getSku() == null || form.getSku().isBlank()
                ? variant.getSku() : normalizeCode(form.getSku()));
        applyVariantForm(variant, form);
        requireFreeSku(variant);
        requireFreeCombination(variant, true);
        applyVariantImage(variant, form, oldImageUrl);
        return productVariantRepository.save(variant);
    }

    /**
     * Ngừng bán / bán lại biến thể.
     */
    @Override
    @Transactional
    public ProductVariant toggleVariantStatus(Integer productId, Integer variantId) {
        ProductVariant variant = requireVariant(productId, variantId);
        variant.setStatus(variant.getStatus() == VariantStatus.ACTIVE ? VariantStatus.INACTIVE : VariantStatus.ACTIVE);
        return productVariantRepository.save(variant);
    }

    /**
     * Xoá biến thể: chỉ cho xoá những biến thể CHƯA từng vào đơn hàng
     * (order_items giữ lịch sử theo FK) – còn lại hướng dẫn admin chuyển sang "Ngừng bán".
     */
    @Override
    @Transactional
    public void deleteVariant(Integer productId, Integer variantId) {
        ProductVariant variant = requireVariant(productId, variantId);
            if (orderItemRepository.existsByProductVariantId(variantId)) {
            throw new BusinessException("Biến thể " + variant.getSku()
                    + " đã có trong đơn hàng nên không thể xoá. Hãy chuyển sang trạng thái \"Ngừng bán\".");
        }
        if (cartItemRepository.existsByProductVariantId(variantId)) {
            throw new BusinessException("Biến thể " + variant.getSku()
                    + " đang nằm trong giỏ hàng của khách nên không thể xoá. Hãy chuyển sang \"Ngừng bán\", hoặc đợi khách xoá khỏi giỏ rồi xoá lại.");
        }
        String imageUrl = variant.getImageUrl();
        productVariantRepository.delete(variant);
        deleteVariantImageIfUnused(imageUrl, variantId);
    }

    /**
     * Thêm NHIỀU biến thể trong một lần: kiểm tra TẤT CẢ các dòng trước khi lưu (all-or-nothing),
     * lỗi dòng nào báo đúng số dòng đó. Trùng SKU / trùng tổ hợp bị chặn cả trong lô lẫn dưới CSDL.
     */
    @Override
    @Transactional
    public List<ProductVariant> createVariantsBulk(Integer productId, VariantBulkForm form) {
        List<VariantForm> rows = (form == null || form.getRows() == null) ? List.of() : form.getRows();
        if (rows.isEmpty()) {
            throw new BusinessException("Chưa có dòng biến thể nào để thêm.");
        }
        if (rows.size() > MAX_BULK_VARIANTS) {
            throw new BusinessException("Tối đa " + MAX_BULK_VARIANTS
                    + " biến thể mỗi lần thêm. Bạn chia nhỏ danh sách giúp nhé.");
        }
        Product product = requireProduct(productId);

        Set<String> seenSkus = new HashSet<>();
        Set<String> seenCombinations = new HashSet<>();
        List<ProductVariant> prepared = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            VariantForm row = rows.get(i);
            String label = "Dòng " + (i + 1) + ": ";
            try {
                if (row == null) {
                    throw new BusinessException("dòng đang trống, hãy điền đủ thông tin hoặc xoá dòng này.");
                }
                ProductVariant variant = new ProductVariant();
                variant.setSku(resolveNewSku(row.getSku(), product, seenSkus));
                applyVariantForm(variant, row);
                variant.setProduct(product);

                String combination = (variant.getColor() + "|" + variant.getWeightClass()
                        + "|" + variant.getGripSize()).toLowerCase(Locale.ROOT);
                if (!seenSkus.add(variant.getSku())) {
                    throw new BusinessException("SKU \"" + variant.getSku() + "\" bị lặp lại trong danh sách.");
                }
                if (!seenCombinations.add(combination)) {
                    throw new BusinessException("tổ hợp màu/trọng lượng/cỡ cán bị lặp lại trong danh sách.");
                }
                requireFreeSku(variant);
                requireFreeCombination(variant, false);
                String imageUrl = row.getImageUrl() == null ? "" : row.getImageUrl().trim();
                if (imageUrl.length() > 500) {
                    throw new BusinessException("Đường dẫn ảnh tối đa 500 ký tự.");
                }
                applyVariantImage(variant, row, null);
                prepared.add(variant);
            } catch (BusinessException ex) {
                throw new BusinessException(label + ex.getMessage());
            }
        }
        return productVariantRepository.saveAll(prepared);
    }

    /**
     * Xoá TẤT CẢ biến thể của sản phẩm trong một lần. Biến thể đã có trong đơn hàng
     * được GIỮ LẠI (luật cũ của deleteVariant) – admin chuyển "Ngừng bán" nếu muốn ẩn.
     */
    @Override
    @Transactional
    public int deleteVariantsBulk(Integer productId) {
        requireProduct(productId);
        List<ProductVariant> variants =
                productVariantRepository.findByProductIdOrderByColorAscWeightClassAscGripSizeAsc(productId);
        if (variants.isEmpty()) {
            throw new BusinessException("Sản phẩm này chưa có biến thể nào để xoá.");
        }
        int deleted = 0;
        for (ProductVariant variant : variants) {
                  if (orderItemRepository.existsByProductVariantId(variant.getId())
                    || cartItemRepository.existsByProductVariantId(variant.getId())) {
                continue;
            }
            String imageUrl = variant.getImageUrl();
            productVariantRepository.delete(variant);
            deleteVariantImageIfUnused(imageUrl, variant.getId());
            deleted++;
        }
        if (deleted == 0) {
             throw new BusinessException("Không xoá được biến thể nào: tất cả đã có trong đơn hàng hoặc đang nằm trong giỏ hàng của khách. "
                    + "Hãy chuyển sang \"Ngừng bán\" để ẩn khỏi trang khách.");
        }
        return deleted;
    }

    // ==================== CẬP NHẬT GIÁ HÀNG LOẠT ====================
    /**
     * Cập nhật giá cho NHIỀU biến thể được tích chọn (mục 13 – mức Khá, thay cho bảng promotion):
     * – DISCOUNT: lấy Giá gốc (hoặc giá đang bán) làm giá gốc, đặt giá bán = giá gốc giảm %;
     * – CLEAR_DISCOUNT: trả giá bán về Giá gốc rồi xoá Giá gốc.
     * Chỉ tác động lên biến thể THUỘC sản phẩm đang mở và giữ ràng buộc CK_variants_original (original ≥ price).
     *
     * @return số biến thể thực sự được cập nhật
     */
    @Override
    @Transactional
    public int updatePricesBulk(Integer productId, BulkPriceForm form) {
        requireProduct(productId);

        List<Integer> variantIds = form.getVariantIds() == null ? List.of() : form.getVariantIds().stream()
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (variantIds.isEmpty()) {
            throw new BusinessException("Bạn hãy tích chọn ít nhất một biến thể để cập nhật giá.");
        }

        BulkPriceMode mode = form.getMode() == null ? BulkPriceMode.DISCOUNT : form.getMode();
        BigDecimal percent = form.getPercent() == null ? BigDecimal.ZERO : form.getPercent();
        if (mode == BulkPriceMode.DISCOUNT
                && (percent.signum() <= 0 || percent.compareTo(MAX_DISCOUNT_PERCENT) > 0)) {
            throw new BusinessException("Phần trăm giảm giá phải lớn hơn 0 và không quá "
                    + MAX_DISCOUNT_PERCENT.toPlainString() + "%. Bạn nhập lại giúp nhé.");
        }

        int updated = 0;
        for (Integer variantId : variantIds) {
            // findByIdAndProductId: id lạ / biến thể của sản phẩm khác thì bỏ qua, không lộ dữ liệu
            ProductVariant variant = productVariantRepository.findByIdAndProductId(variantId, productId)
                    .orElse(null);
            if (variant == null) {
                continue;
            }

            if (!applyPriceMode(variant, mode, percent)) {
                continue;
            }
            productVariantRepository.save(variant);
            updated++;
        }

        if (updated == 0) {
            throw new BusinessException("Không có biến thể nào cần cập nhật: "
                    + (mode == BulkPriceMode.DISCOUNT
                    ? "phần trăm giảm quá nhỏ (giá làm tròn về giá cũ)."
                    : "các biến thể đã chọn chưa có Giá gốc."));
        }
        return updated;
    }

    /**
     * Áp một mức giảm / bỏ giảm lên MỘT biến thể. Trả về true nếu có thay đổi.
     * Dùng chung cho cả đường theo biến thể và đường theo sản phẩm để hai nơi
     * không bao giờ lệch nhau về làm tròn hay ràng buộc original >= price.
     */
    private boolean applyPriceMode(ProductVariant variant, BulkPriceMode mode, BigDecimal percent) {
        if (mode == BulkPriceMode.DISCOUNT) {
            BigDecimal base = variant.getOriginalPrice() != null ? variant.getOriginalPrice() : variant.getPrice();
            BigDecimal newPrice = roundToThousand(base.multiply(HUNDRED.subtract(percent))
                    .divide(HUNDRED, 0, RoundingMode.HALF_UP));
            if (newPrice.compareTo(base) >= 0) {
                return false;   // làm tròn về đúng giá cũ ⇒ không còn ý nghĩa giảm giá
            }
            variant.setOriginalPrice(base);
            variant.setPrice(newPrice);
            return true;
        }
        if (variant.getOriginalPrice() == null) {
            return false;       // không có Giá gốc thì không có gì để bỏ
        }
        variant.setPrice(variant.getOriginalPrice());
        variant.setOriginalPrice(null);
        return true;
    }

    /**
     * Áp giá theo SẢN PHẨM: một mức % cho mọi biến thể của các sản phẩm được chọn.
     * Sản phẩm chưa có biến thể / đã xoá mềm / không đổi giá được BỎ QUA và đếm lại,
     * không làm hỏng cả lô và không im lặng.
     */
    @Override
    @Transactional
    public ProductSaleResult applySaleToProducts(ProductSaleForm form) {
        BulkPriceMode mode = form.getMode() == null ? BulkPriceMode.DISCOUNT : form.getMode();
        BigDecimal percent = form.getPercent() == null ? BigDecimal.ZERO : form.getPercent();
        if (mode == BulkPriceMode.DISCOUNT
                && (percent.signum() <= 0 || percent.compareTo(MAX_DISCOUNT_PERCENT) > 0)) {
            throw new BusinessException("Phần trăm giảm giá phải lớn hơn 0 và không quá "
                    + MAX_DISCOUNT_PERCENT.toPlainString() + "%. Bạn nhập lại giúp nhé.");
        }

        List<Integer> productIds;
        if (form.isAllFiltered()) {
            String kw = (form.getKeyword() == null || form.getKeyword().isBlank()) ? null : form.getKeyword().trim();
            productIds = productRepository.searchForAdmin(form.getStatus(), form.getBrandId(),
                            form.getCategoryId(), kw, PageRequest.of(0, MAX_SALE_PRODUCTS))
                    .getContent().stream().map(Product::getId).toList();
            if (productIds.isEmpty()) {
                throw new BusinessException("Bộ lọc hiện tại không khớp sản phẩm nào để áp giá.");
            }
        } else {
            productIds = form.getProductIds() == null ? List.of() : form.getProductIds().stream()
                    .filter(java.util.Objects::nonNull).distinct().toList();
            if (productIds.isEmpty()) {
                throw new BusinessException("Bạn hãy tích chọn ít nhất một sản phẩm, "
                        + "hoặc bật \"Áp cho tất cả sản phẩm khớp bộ lọc\".");
            }
            if (productIds.size() > MAX_SALE_PRODUCTS) {
                throw new BusinessException("Tối đa " + MAX_SALE_PRODUCTS
                        + " sản phẩm mỗi lần. Bạn chia nhỏ danh sách giúp nhé.");
            }
        }

        Map<Integer, List<ProductVariant>> byProduct = productVariantRepository.findByProductIdIn(productIds)
                .stream().collect(Collectors.groupingBy(variant -> variant.getProduct().getId()));

        int touched = 0, updated = 0, skipped = 0;
        for (Integer productId : productIds) {
            Product product = productRepository.findDetailById(productId).orElse(null);
            if (product == null || product.isDeleted()) {
                skipped++;
                continue;
            }
            List<ProductVariant> variants = byProduct.getOrDefault(productId, List.of());
            if (variants.isEmpty()) {
                skipped++;
                continue;
            }
            int changed = 0;
            for (ProductVariant variant : variants) {
                if (!applyPriceMode(variant, mode, percent)) {
                    continue;
                }
                productVariantRepository.save(variant);
                changed++;
            }
            if (changed == 0) {
                skipped++;
            } else {
                touched++;
                updated += changed;
            }
        }

        if (updated == 0) {
            throw new BusinessException(mode == BulkPriceMode.DISCOUNT
                    ? "Không có biến thể nào đổi giá: phần trăm quá nhỏ nên giá làm tròn về đúng giá cũ."
                    : "Các sản phẩm đã chọn chưa có Giá gốc nên không có gì để bỏ giảm.");
        }
        return new ProductSaleResult(touched, updated, skipped);
    }

    /** Làm tròn giá về mệnh giá 1.000 ₫ cho dễ đọc. */
    private BigDecimal roundToThousand(BigDecimal value) {
        return value.divide(THOUSAND, 0, RoundingMode.HALF_UP).multiply(THOUSAND);
    }

    // ==================== ẢNH SẢN PHẨM ====================

    @Override
    @Transactional(readOnly = true)
    public List<ProductImage> imagesOf(Integer productId) {
        requireProduct(productId);
        return productImageRepository.findByProductIdOrderBySortOrderAscIdAsc(productId);
    }

    /** Tải ảnh lên: ảnh đầu tiên tự thành ảnh chính; nếu chọn "đặt làm ảnh chính" thì thay ảnh chính cũ. */
    @Override
    @Transactional
    public ProductImage addImage(Integer productId, MultipartFile file, boolean makePrimary) {
        Product product = requireProduct(productId);
        String imageUrl = fileStorageService.storeImage(file);

        List<ProductImage> existing = productImageRepository.findByProductIdOrderBySortOrderAscIdAsc(productId);
        boolean firstImage = existing.isEmpty();

        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setImageUrl(imageUrl);
        image.setSortOrder(existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getSortOrder() + 1);
        image.setPrimaryImage(firstImage || makePrimary);
        ProductImage saved = productImageRepository.save(image);

        if (!firstImage && makePrimary) {
            // Bỏ cờ ảnh chính cũ SAU khi đã ghi ảnh mới (unique index UX_product_images_primary chỉ cho 1 dòng).
            productImageRepository.findFirstByProductIdAndPrimaryImageTrue(productId)
                    .filter(current -> !current.getId().equals(saved.getId()))
                    .ifPresent(current -> {
                        current.setPrimaryImage(false);
                        productImageRepository.save(current);
                    });
        }
        return saved;
    }

    /** Đặt ảnh làm ảnh chính: tắt ảnh chính cũ trước rồi bật ảnh mới. */
    @Override
    @Transactional
    public ProductImage makePrimary(Integer productId, Integer imageId) {
        ProductImage image = requireImage(productId, imageId);
        if (image.isPrimaryImage()) {
            return image;
        }
        productImageRepository.findFirstByProductIdAndPrimaryImageTrue(productId).ifPresent(current -> {
            current.setPrimaryImage(false);
            productImageRepository.saveAndFlush(current);
        });
        image.setPrimaryImage(true);
        return productImageRepository.save(image);
    }

    /** Gỡ ảnh: xoá bản ghi + file đã upload; nếu là ảnh chính thì ảnh kế tiếp lên thay. */
    @Override
    @Transactional
    public void deleteImage(Integer productId, Integer imageId) {
        ProductImage image = requireImage(productId, imageId);
        boolean wasPrimary = image.isPrimaryImage();
        String imageUrl = image.getImageUrl();

        productImageRepository.delete(image);
        productImageRepository.flush();   // nhả unique index trước khi gán ảnh chính mới

        if (wasPrimary) {
            productImageRepository.findByProductIdOrderBySortOrderAscIdAsc(productId).stream().findFirst()
                    .ifPresent(next -> {
                        next.setPrimaryImage(true);
                        productImageRepository.save(next);
                    });
        }
        fileStorageService.deleteIfUploaded(imageUrl);
    }

    // ==================== HÀM NỘI BỘ ====================

    private ProductRow toRow(Product product, List<ProductVariant> variants, String thumbnailUrl) {
        List<ProductVariant> sellable = variants.stream()
                .filter(variant -> variant.getStatus() == VariantStatus.ACTIVE)
                .toList();
        BigDecimal minPrice = sellable.stream()
                .map(ProductVariant::getPrice)
                .min(Comparator.naturalOrder())
                .orElse(null);
        long totalStock = sellable.stream().mapToLong(ProductVariant::getStockQuantity).sum();
        return new ProductRow(product, minPrice, totalStock, sellable.size(), thumbnailUrl);
    }

    /**
     * Mã nội bộ của biến thể mới. Admin nhập thì dùng (chuẩn hoá như cũ);
     * để trống thì sinh "MÃ-SẢN-PHẨM-NN" với NN là số nhỏ nhất chưa bị chiếm.
     * Kiểm tra cả CSDL (existsBySku) lẫn các dòng đã chuẩn bị trong lô, nên
     * không thể trùng — kể cả khi 40 dòng cùng lưu một lần.
     */
    private String resolveNewSku(String rawSku, Product product, Set<String> takenInBatch) {
        if (rawSku != null && !rawSku.isBlank()) {
            return normalizeCode(rawSku);
        }
        String prefix = normalizeCode(product.getProductCode()) + "-";
        for (int i = 1; i <= 999; i++) {
            String candidate = prefix + (i < 10 ? "0" + i : String.valueOf(i));
            if (candidate.length() > 50) {
                break;
            }
            if (!takenInBatch.contains(candidate) && !productVariantRepository.existsBySku(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException("Không sinh được mã nội bộ cho sản phẩm \""
                + product.getProductCode() + "\". Mã sản phẩm quá dài hoặc đã hết dải số.");
    }

    private String normalizeCode(String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (code.isEmpty() || code.length() > 50) {
            throw new BusinessException("Mã (SKU/mã sản phẩm) phải có từ 1 đến 50 ký tự.");
        }
        return code;
    }

    private void applyProductForm(Product product, ProductForm form) {
        Brand brand = brandRepository.findByIdAndDeletedFalse(form.getBrandId())
                .orElseThrow(() -> new BusinessException("Hãng sản xuất không tồn tại hoặc đã bị xoá."));
        Category category = categoryRepository.findByIdAndDeletedFalse(form.getCategoryId())
                .orElseThrow(() -> new BusinessException("Loại (lối chơi) không tồn tại hoặc đã bị xoá."));

        product.setName(form.getName() == null ? "" : form.getName().trim());
        product.setBrand(brand);
        product.setCategory(category);
        product.setDescription(trimToNull(form.getDescription()));
        product.setLengthMm(form.getLengthMm());
        product.setBalancePointMm(form.getBalancePointMm());
        product.setBalanceType(form.getBalanceType());
        product.setShaftFlexibility(form.getShaftFlexibility());
        product.setMaxTensionKg(form.getMaxTensionKg());
        FrameMaterial frameMaterial = form.getFrameMaterialId() == null ? null
                : frameMaterialRepository.findByIdAndDeletedFalse(form.getFrameMaterialId())
                .orElseThrow(() -> new BusinessException(
                        "Chất liệu khung không tồn tại hoặc đã bị xoá. Bạn chọn lại giúp nhé."));
        product.setFrameMaterialCatalog(frameMaterial);
        product.setFrameMaterial(frameMaterial == null ? null : frameMaterial.getName());
        // Chọn từ danh mục: id là nguồn sự thật, cột chữ là bản sao tên để trang
        // so sánh / chi tiết / giỏ hàng đọc như cũ (không phải sửa các trang đó).
        ShaftMaterial shaftMaterial = form.getShaftMaterialId() == null ? null
                : shaftMaterialRepository.findByIdAndDeletedFalse(form.getShaftMaterialId())
                .orElseThrow(() -> new BusinessException(
                        "Chất liệu thân vợt không tồn tại hoặc đã bị xoá. Bạn chọn lại giúp nhé."));
        product.setShaftMaterialCatalog(shaftMaterial);
        product.setShaftMaterial(shaftMaterial == null ? null : shaftMaterial.getName());
        product.setStatus(form.getStatus() == null ? ProductStatus.ACTIVE : form.getStatus());
    }

    /** Chuẩn hoá + kiểm tra luật của biến thể rồi gán vào entity. */
    private void applyVariantForm(ProductVariant variant, VariantForm form) {
        // Chuẩn hoá màu ngay khi lưu để "Xanh", "xanh", "  XANH " không sinh thêm màu mới.
        String color = ColorNames.normalize(form.getColor());
        String weightClass = form.getWeightClass() == null ? "" : form.getWeightClass().trim().toUpperCase(Locale.ROOT);
        String gripSize = form.getGripSize() == null ? "" : form.getGripSize().trim().toUpperCase(Locale.ROOT);

        if (color == null || color.isEmpty()) {
            throw new BusinessException("Vui lòng nhập màu sắc của biến thể.");
        }
        if (!color.matches("[\\p{L}\\p{N} .\\-/]+")) {
            throw new BusinessException("Màu sắc chỉ gồm chữ, số, khoảng trắng và . - / – bỏ ký tự lạ như ? ! @ nhé.");
        }
        if (!WEIGHT_CLASSES.contains(weightClass)) {
            throw new BusinessException("Trọng lượng chỉ nhận 2U, 3U, 4U hoặc 5U.");
        }
        if (!GRIP_SIZES.contains(gripSize)) {
            throw new BusinessException("Cỡ cán chỉ nhận G3, G4, G5 hoặc G6.");
        }

        BigDecimal price = form.getPrice();
        if (price == null || price.signum() <= 0) {
            throw new BusinessException("Giá bán phải lớn hơn 0 ₫.");
        }
        price = price.setScale(0, RoundingMode.HALF_UP);
        if (price.compareTo(MAX_VARIANT_PRICE) > 0) {
            throw new BusinessException("Giá bán tối đa 100.000.000 ₫ – bạn nhập lại giúp nhé.");
        }

        BigDecimal originalPrice = form.getOriginalPrice();
        if (originalPrice != null) {
            originalPrice = originalPrice.setScale(0, RoundingMode.HALF_UP);
            if (originalPrice.compareTo(MAX_VARIANT_PRICE) > 0) {
                throw new BusinessException("Giá gốc tối đa 100.000.000 ₫ – bạn nhập lại giúp nhé.");
            }
            if (originalPrice.signum() == 0) {
                originalPrice = null;
            } else if (originalPrice.compareTo(price) < 0) {
                throw new BusinessException("Giá gốc phải lớn hơn hoặc bằng giá bán.");
            }
        }
        if (form.getStockQuantity() < 0) {
            throw new BusinessException("Tồn kho không được âm.");
        }
        if (form.getStockQuantity() > MAX_VARIANT_STOCK) {
            throw new BusinessException("Tồn kho tối đa " + MAX_VARIANT_STOCK + " chiếc mỗi biến thể.");
        }

        variant.setColor(color);
        variant.setWeightClass(weightClass);
        variant.setGripSize(gripSize);
        variant.setPrice(price);
        variant.setOriginalPrice(originalPrice);
        variant.setStockQuantity(form.getStockQuantity());
        variant.setStatus(form.getStatus() == null ? VariantStatus.ACTIVE : form.getStatus());
    }

    /**
     * Gán ảnh cho biến thể theo thứ tự ưu tiên:
     * 1. file mới tải lên (lưu qua FileStorageService, đổi tên UUID);
     * 2. đường dẫn ảnh nhập tay (giữ tương thích dữ liệu seed);
     * 3. nếu admin tích "gỡ ảnh" thì để trống.
     * Khi ảnh thay đổi, file upload cũ được xoá để không rác thư mục uploads.
     */
    private void applyVariantImage(ProductVariant variant, VariantForm form, String oldImageUrl) {
        String imageUrl = trimToNull(form.getImageUrl());
        if (form.getImageFile() != null && !form.getImageFile().isEmpty()) {
            imageUrl = fileStorageService.storeImage(form.getImageFile());
        } else if (form.isRemoveImage()) {
            imageUrl = null;
        }
        variant.setImageUrl(imageUrl);
        if (oldImageUrl != null && !oldImageUrl.equals(imageUrl)) {
            deleteVariantImageIfUnused(oldImageUrl, variant.getId());
        }
    }

    /**
     * Xoá file upload của biến thể, nhưng chỉ khi không còn ảnh sản phẩm / biến thể khác dùng cùng URL.
     * Admin có thể nhập tay URL của một ảnh đã upload cho biến thể; nếu xoá thẳng file thì
     * bộ ảnh sản phẩm cũng mất ảnh theo.
     */
    private void deleteVariantImageIfUnused(String imageUrl, Integer variantId) {
        if (imageUrl == null) {
            return;
        }
        if (productImageRepository.existsByImageUrl(imageUrl)
                || productVariantRepository.existsByImageUrlAndIdNot(imageUrl, variantId)) {
            return;
        }
        fileStorageService.deleteIfUploaded(imageUrl);
    }

    private void requireFreeSku(ProductVariant variant) {
        boolean taken = variant.getId() == null
                ? productVariantRepository.existsBySku(variant.getSku())
                : productVariantRepository.existsBySkuAndIdNot(variant.getSku(), variant.getId());
        if (taken) {
            throw new BusinessException("SKU \"" + variant.getSku() + "\" đã tồn tại ở một biến thể khác.");
        }
    }

    private void requireFreeCombination(ProductVariant variant, boolean updating) {
        Integer productId = variant.getProduct().getId();
        boolean duplicated = updating
                ? productVariantRepository.existsByProductIdAndColorAndWeightClassAndGripSizeAndIdNot(
                productId, variant.getColor(), variant.getWeightClass(), variant.getGripSize(), variant.getId())
                : productVariantRepository.existsByProductIdAndColorAndWeightClassAndGripSize(
                productId, variant.getColor(), variant.getWeightClass(), variant.getGripSize());
        if (duplicated) {
            throw new BusinessException("Sản phẩm đã có biến thể " + variant.getColor() + " – "
                    + variant.getWeightClass() + " – " + variant.getGripSize()
                    + ". Mỗi tổ hợp màu/trọng lượng/cỡ cán chỉ được tạo một lần.");
        }
    }

    private ProductVariant requireVariant(Integer productId, Integer variantId) {
        return productVariantRepository.findByIdAndProductId(variantId, productId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy biến thể cần xử lý."));
    }

    private ProductImage requireImage(Integer productId, Integer imageId) {
        return productImageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy ảnh cần xử lý."));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
