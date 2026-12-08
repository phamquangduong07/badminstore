package com.example.demo.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Ảnh vượt trần multipart: báo tiếng Việt rồi quay lại trang vừa đứng, không đổ trang lỗi. */
@ControllerAdvice
public class UploadTooLargeAdvice {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handle(MaxUploadSizeExceededException ex, HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("errorMessage",
                "Ảnh tải lên quá lớn (mỗi ảnh tối đa 5 MB, cả đợt tối đa 50 MB). Bạn chọn ảnh nhẹ hơn rồi thử lại nhé.");
        // Chỉ lấy PATH của Referer, bỏ host → không thành lỗ open-redirect.
        String path = "/admin/san-pham";
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            try { path = URI.create(referer).getPath(); } catch (Exception ignored) { }
        }
        return "redirect:" + path;
    }
}