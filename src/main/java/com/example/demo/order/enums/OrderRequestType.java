package com.example.demo.order.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Loại yêu cầu khách gửi cho nhân viên xử lý.
 * CANCEL: đơn đang giao, khách muốn huỷ (đã bàn cho vận chuyển nên không tự huỷ được).
 * RETURN: đơn đã giao, khách muốn hoàn trả 100%.
 */
@Getter
@RequiredArgsConstructor
public enum OrderRequestType {

    CANCEL("Huỷ đơn"),
    RETURN("Hoàn trả");

    private final String label;
}