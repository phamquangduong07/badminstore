package com.example.demo.checkout.service;

import com.example.demo.checkout.dto.CheckoutForm;
import com.example.demo.checkout.dto.CheckoutSummary;
import com.example.demo.order.entity.Order;
import com.example.demo.user.entity.UserAddress;
import com.example.demo.voucher.entity.Voucher;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * Bước đặt hàng online: xem trước đơn và tạo đơn thật.
 *
 * Nguyên tắc (AGENTS.md mục 4.5):
 * – tất cả tiền (đơn giá, tạm tính, phí ship, giảm giá, tổng) đều tính lại từ DB, KHÔNG nhận từ form;
 * – kiểm tra biến thể + sản phẩm còn bán và còn đủ tồn kho ngay lúc đặt;
 * – trong 1 transaction: orders + order_items (snapshot) + payments + order_status_histories
 *   + tăng lượt voucher (atomic) + xoá cart_items;
 * – đơn mới ở PENDING, stock_deducted = 0 (kho chỉ bị trừ khi admin xác nhận đơn).
 */
public interface CheckoutService {

    /** Phí cố định của shop – CHỈ dùng khi tích hợp GHN bị tắt trong cấu hình (bình thường phí lấy từ API GHN). */
    public static final BigDecimal SHIPPING_FEE = new BigDecimal("30000");

    CheckoutSummary preview(Integer userId, String rawVoucherCode);

    CheckoutSummary preview(Integer userId, String rawVoucherCode, Integer addressId);

    Order placeOrder(Integer userId, CheckoutForm form);

    Optional<UserAddress> defaultAddress(Integer userId);

    /**
     * Phí cố định của shop khi GHN tắt. KHÔNG còn miễn phí theo giá trị đơn:
     * mọi đơn online đều trả phí giao hàng. Giữ tham số subtotal để mọi nơi đang gọi
     * không phải sửa chữ ký — nhờ vậy không caller nào còn tạo ra phí 0 theo ngưỡng.
     */
    public static BigDecimal shippingFeeFor(BigDecimal subtotal) {
        return SHIPPING_FEE;
    }
}
