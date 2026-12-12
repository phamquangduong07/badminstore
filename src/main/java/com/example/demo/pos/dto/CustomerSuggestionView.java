package com.example.demo.pos.dto;

/**
 * Một dòng gợi ý khách quen ở màn bán tại quầy (khớp CHỨA số điện thoại).
 * Không mang cờ found như CustomerLookupView vì đây là danh sách, dòng nào cũng tồn tại.
 */
public record CustomerSuggestionView(String fullName, String email, String phone) {
}