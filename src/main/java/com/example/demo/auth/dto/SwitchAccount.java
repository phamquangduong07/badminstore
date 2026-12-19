package com.example.demo.auth.dto;

import com.example.demo.user.enums.UserRole;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Một tài khoản đã đăng nhập trong phiên này, được phép chuyển qua lại.
 * KHÔNG giữ mật khẩu / hash / entity — chỉ đủ thông tin để hiện tên và vai trò.
 * Dùng class + @Getter (không phải record) để Thymeleaf/SpEL đọc được bằng getter.
 */
@Getter
@RequiredArgsConstructor
public class SwitchAccount {

    private final Integer userId;
    private final String email;
    private final String fullName;
    private final UserRole role;

    public String getRoleLabel() {
        return role == null ? "" : role.getLabel();
    }

    /** Màu badge theo vai trò, khớp quy ước đang dùng ở trang người dùng. */
    public String getBadgeClass() {
        if (role == null) {
            return "text-bg-secondary";
        }
        return switch (role) {
            case ADMIN -> "text-bg-primary";
            case STAFF -> "text-bg-info";
            case CUSTOMER -> "text-bg-secondary";
        };
    }

    /** Vào khu quản trị hay về cửa hàng sau khi chuyển. */
    public String getLandingUrl() {
        return role == UserRole.CUSTOMER ? "/" : "/admin";
    }
}