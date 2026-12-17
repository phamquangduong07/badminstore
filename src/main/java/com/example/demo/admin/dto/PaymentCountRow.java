package com.example.demo.admin.dto;

import com.example.demo.payment.enums.PaymentMethod;

/** Số đơn theo một phương thức thanh toán (đã bỏ đơn huỷ) – dùng cho biểu đồ cơ cấu thanh toán. */
public record PaymentCountRow(PaymentMethod paymentMethod, long total) {
}