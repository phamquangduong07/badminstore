package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.BulkPriceForm;
import com.example.demo.catalog.dto.ProductForm;
import com.example.demo.catalog.dto.ProductRow;
import com.example.demo.catalog.dto.ProductSaleForm;
import com.example.demo.catalog.dto.ProductSaleResult;
import com.example.demo.catalog.dto.VariantBulkForm;
import com.example.demo.catalog.dto.VariantForm;
import com.example.demo.catalog.entity.*;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.entity.FrameMaterial;
import com.example.demo.catalog.entity.ShaftMaterial;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.web.multipart.MultipartFile;

/**
 * Quản trị danh mục bán hàng: sản phẩm, biến thể (giá + tồn kho) và bộ ảnh.
 *
 * Nguyên tắc:
 * – xoá sản phẩm là XOÁ MỀM (is_deleted = 1) để không phá dữ liệu đơn hàng cũ;
 * – biến thể đã xuất hiện trong đơn hàng thì KHÔNG cho xoá, chỉ được "ngừng bán";
 * – mọi luật của BadStore.sql (CK/UQ) đều được kiểm tra trước và báo lỗi tiếng Việt dễ hiểu;
 * – ảnh upload đi qua FileStorageService (giới hạn 5 MB, kiểm tra MIME + đổi tên file).
 */
public interface AdminProductService {

    public static final int PAGE_SIZE = 10;

    Page<ProductRow> search(String keyword, Integer brandId, Integer categoryId, ProductStatus status, int pageNumber);

    List<Brand> brands();

    List<Category> categories();

    /** Danh mục chất liệu thân vợt cho ô chọn ở form sản phẩm. */
    List<ShaftMaterial> shaftMaterials();

    /** Danh mục chất liệu khung vợt cho ô chọn ở form sản phẩm. */
    List<FrameMaterial> frameMaterials();
    /**
     * Các mức cân nặng cho ô chọn của form biến thể (đang hoạt động, theo thứ tự hiển thị).
     * Nếu biến thể đang sửa dùng một mã đã bị xoá mềm thì vẫn kèm mã đó để không mất giá trị hiện tại.
     */
    List<WeightClass> weightClassOptions(String currentCode);

    Product requireProduct(Integer id);

    Product createProduct(ProductForm form);

    Product updateProduct(Integer id, ProductForm form);

    Product toggleProductStatus(Integer id);

    Product softDeleteProduct(Integer id);

    List<ProductVariant> variantsOf(Integer productId);

    ProductVariant requireVariantOf(Integer productId, Integer variantId);

    ProductVariant createVariant(Integer productId, VariantForm form);

    ProductVariant updateVariant(Integer productId, Integer variantId, VariantForm form);

    List<ProductVariant> createVariantsBulk(Integer productId, VariantBulkForm form);

    ProductVariant toggleVariantStatus(Integer productId, Integer variantId);

    void deleteVariant(Integer productId, Integer variantId);

    int deleteVariantsBulk(Integer productId);

    int updatePricesBulk(Integer productId, BulkPriceForm form);

    /** Áp một mức giảm / bỏ giảm cho MỌI biến thể của nhiều sản phẩm cùng lúc. */
    ProductSaleResult applySaleToProducts(ProductSaleForm form);

    List<ProductImage> imagesOf(Integer productId);

    ProductImage addImage(Integer productId, MultipartFile file, boolean makePrimary);

    ProductImage makePrimary(Integer productId, Integer imageId);

    void deleteImage(Integer productId, Integer imageId);
}
