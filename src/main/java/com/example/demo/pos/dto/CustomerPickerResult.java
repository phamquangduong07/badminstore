package com.example.demo.pos.dto;

import java.util.List;

/**
 * Kết quả tra khách ở bảng chọn khách (modal POS).
 * Tái dùng CustomerSuggestionView cho từng dòng – cùng 3 trường, không nhân bản record.
 * total = tổng số khách khớp bộ lọc (không chỉ trang đang trả) để hiện
 * "còn N kết quả, gõ thêm để thu hẹp" thay vì im lặng cắt bớt.
 *
 * KHÔNG trả thẳng User: entity có passwordHash, serialize ra JSON là lộ hash.
 */
public record CustomerPickerResult(List<CustomerSuggestionView> customers, long total) {

    public boolean truncated() {
        return total > (customers == null ? 0 : customers.size());
    }
}