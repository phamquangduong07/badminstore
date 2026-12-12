package com.example.demo.catalog.dto;

import com.example.demo.catalog.enums.BulkPriceMode;
import com.example.demo.catalog.enums.ProductStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * Áp giá hàng loạt theo SẢN PHẨM (không theo từng biến thể).
 * Một mức % áp cho mọi biến thể của các sản phẩm được chọn – cùng một mẫu vợt
 * khác màu thì giảm như nhau. Dùng lại BulkPriceMode và cặp cột original_price/price,
 * KHÔNG thêm bảng mới nên không phải sửa BadStore_full.sql.
 */
@Getter
@Setter
public class ProductSaleForm {

    /** Id sản phẩm được tích trên trang danh sách. */
    private List<Integer> productIds = new ArrayList<>();

    /** Bật = áp cho mọi sản phẩm khớp bộ lọc, bỏ qua danh sách tích. */
    private boolean allFiltered;

    /** Bộ lọc đang xem, gửi kèm để "áp tất cả" resolve đúng tập sản phẩm. */
    private String keyword;
    private Integer brandId;
    private Integer categoryId;
    private ProductStatus status;

    @NotNull(message = "Vui lòng chọn kiểu cập nhật giá.")
    private BulkPriceMode mode = BulkPriceMode.DISCOUNT;

    @DecimalMin(value = "0", message = "Phần trăm giảm giá không được âm.")
    @DecimalMax(value = "90", message = "Phần trăm giảm giá tối đa 90%.")
    private BigDecimal percent = new BigDecimal("10");
}