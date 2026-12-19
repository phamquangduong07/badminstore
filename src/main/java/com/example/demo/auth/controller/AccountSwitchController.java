package com.example.demo.auth.controller;

import com.example.demo.auth.service.AccountSwitchService;
import com.example.demo.auth.service.CustomUserDetails;
import com.example.demo.common.exception.BusinessException;
import com.example.demo.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Chuyển sang tài khoản khác ĐÃ đăng nhập trong phiên này (tiện cho demo nhiều vai trò).
 *
 * POST + CSRF: chuyển danh tính là thao tác đổi trạng thái phiên, không được làm bằng GET.
 * Đích đến suy ra từ VAI TRÒ, không nhận URL từ request ⇒ không có open-redirect.
 */
@Controller
@RequiredArgsConstructor
public class AccountSwitchController {

    private static final Logger log = LoggerFactory.getLogger(AccountSwitchController.class);

    private final AccountSwitchService accountSwitchService;

    @PostMapping("/chuyen-tai-khoan")
    public String switchAccount(@RequestParam("userId") Integer userId,
                                HttpSession session,
                                Authentication current,
                                HttpServletRequest request,
                                HttpServletResponse response,
                                RedirectAttributes redirectAttributes) {
        String from = current != null ? current.getName() : "(ẩn danh)";
        try {
            User user = accountSwitchService.requireSwitchable(session, userId);
            CustomUserDetails principal = CustomUserDetails.from(user);
            Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                    principal, null, principal.getAuthorities());

            // Đổi id phiên để chống session fixation; attribute (gồm danh sách) được giữ lại.
            request.changeSessionId();
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            new HttpSessionSecurityContextRepository().saveContext(context, request, response);

            accountSwitchService.remember(session, principal);
            log.info("Chuyển tài khoản: {} → {} ({})", from, user.getEmail(), principal.getRole());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đang dùng tài khoản " + user.getEmail() + " (" + principal.getRole().getLabel() + ").");
            return "redirect:" + (principal.isAdmin() || principal.getRole().name().equals("STAFF")
                    ? "/admin" : "/");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/";
        }
    }
}