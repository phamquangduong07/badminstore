package com.example.demo.auth.service;

import com.example.demo.auth.dto.SwitchAccount;
import com.example.demo.common.exception.BusinessException;
import com.example.demo.user.entity.User;
import com.example.demo.user.enums.UserStatus;
import com.example.demo.user.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Danh sách tài khoản ĐÃ ĐĂNG NHẬP trong phiên hiện tại (chuyển tài khoản khi demo).
 *
 * Nguyên tắc an toàn:
 * – chỉ nhớ tài khoản mà người dùng đã tự đăng nhập bằng mật khẩu trong phiên này;
 *   không có đường nào để "chuyển" sang tài khoản chưa từng xác thực ⇒ không leo quyền;
 * – danh sách nằm trong session, mất khi đăng xuất (invalidateHttpSession) hoặc hết phiên;
 * – mỗi lần chuyển đều đọc lại CSDL: tài khoản bị khoá / đổi vai trò có hiệu lực ngay.
 */
@Service
@RequiredArgsConstructor
public class AccountSwitchService {

    public static final String SESSION_KEY = "BADSTORE_SWITCH_ACCOUNTS";

    private final UserRepository userRepository;

    /**
     * Bật/tắt chức năng chuyển tài khoản. MẶC ĐỊNH TẮT để buổi trình bày không có nút lạ.
     * Bật khi test: app.demo.account-switcher=true trong application-local.yml.
     * Tắt ở đây là tắt CẢ giao diện lẫn endpoint, không chỉ ẩn nút.
     */
    @Value("${app.demo.account-switcher:false}")
    private boolean switcherEnabled;

    @SuppressWarnings("unchecked")
    public List<SwitchAccount> list(HttpSession session) {
        if (!switcherEnabled || session == null) {
            return List.of();
        }
        Object raw = session.getAttribute(SESSION_KEY);
        return raw instanceof List<?> ? List.copyOf((List<SwitchAccount>) raw) : List.of();
    }

    /** Ghi nhớ tài khoản đang đăng nhập. Gọi mỗi lần tải trang nên phải rẻ và không ghi trùng. */
    public List<SwitchAccount> remember(HttpSession session, CustomUserDetails principal) {
        if (!switcherEnabled) {
            return List.of();
        }
        if (session == null || principal == null || principal.getUserId() == null) {
            return list(session);
        }
        List<SwitchAccount> accounts = new ArrayList<>(list(session));
        accounts.removeIf(item -> Objects.equals(item.getUserId(), principal.getUserId()));
        accounts.add(new SwitchAccount(principal.getUserId(), principal.getEmail(),
                principal.getFullName(), principal.getRole()));
        session.setAttribute(SESSION_KEY, List.copyOf(accounts));
        return List.copyOf(accounts);
    }

    /**
     * Kiểm tra tài khoản đích: PHẢI nằm trong danh sách của phiên, còn tồn tại và đang ACTIVE.
     * Trả về entity mới đọc để nơi gọi dựng lại principal theo vai trò/trạng thái hiện tại.
     */
    public User requireSwitchable(HttpSession session, Integer userId) {
        if (!switcherEnabled) {
            throw new BusinessException("Chức năng chuyển tài khoản đang tắt.");
        }
        boolean remembered = list(session).stream()
                .anyMatch(item -> Objects.equals(item.getUserId(), userId));
        if (!remembered) {
            throw new BusinessException("Tài khoản này chưa đăng nhập trong phiên hiện tại nên không chuyển được. "
                    + "Hãy dùng \"Thêm tài khoản\" để đăng nhập trước.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("Tài khoản không còn tồn tại."));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException("Tài khoản " + user.getEmail()
                    + " đang bị khoá hoặc chưa kích hoạt nên không chuyển sang được.");
        }
        return user;
    }
}