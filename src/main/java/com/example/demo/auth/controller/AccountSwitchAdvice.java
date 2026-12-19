package com.example.demo.auth.controller;

import com.example.demo.auth.dto.SwitchAccount;
import com.example.demo.auth.service.AccountSwitchService;
import com.example.demo.auth.service.CustomUserDetails;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Ghi nhớ tài khoản đang đăng nhập + đưa danh sách chuyển tài khoản vào MỌI view.
 *
 * Dùng @ControllerAdvice thay vì sửa SuccessHandler hay SecurityConfig: mọi lần tải trang
 * đều đi qua đây nên danh sách tự nạp, không phải chạm vào luồng đăng nhập đang chạy tốt.
 */
@ControllerAdvice
@RequiredArgsConstructor
public class AccountSwitchAdvice {

    private final AccountSwitchService accountSwitchService;

    @ModelAttribute("switchAccounts")
    public List<SwitchAccount> switchAccounts(HttpSession session, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CustomUserDetails principal)) {
            return accountSwitchService.list(session);
        }
        return accountSwitchService.remember(session, principal);
    }
}