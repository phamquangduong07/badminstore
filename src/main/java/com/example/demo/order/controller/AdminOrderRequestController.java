package com.example.demo.order.controller;

import com.example.demo.auth.service.CustomUserDetails;
import com.example.demo.common.exception.BusinessException;
import com.example.demo.common.util.Pagination;
import com.example.demo.order.entity.Order;
import com.example.demo.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Hàng đợi yêu cầu huỷ / hoàn trả của khách – NHÂN VIÊN và QUẢN TRỊ đều xử lý được
 * (mở trong SecurityConfig.STAFF_ADMIN_URLS) để không phải chờ admin mỗi lần khách muốn huỷ.
 *
 * Duyệt = chạy đúng máy trạng thái của OrderService (cộng kho, trả lượt voucher,
 * hoàn tiền nếu đơn đã PAID). Từ chối = giữ nguyên đơn, chỉ lưu lý do + vết timeline.
 */
@Controller
@RequestMapping("/admin/yeu-cau-huy")
@RequiredArgsConstructor
public class AdminOrderRequestController {

    private static final int PAGE_LINK_WINDOW = 5;

    private final OrderService orderService;

    @GetMapping
    public String list(@RequestParam(name = "page", defaultValue = "1") int page, Model model) {
        Page<Order> requests = orderService.requestsForStaff(page);
        if (requests.getTotalPages() > 0 && page > requests.getTotalPages()) {
            requests = orderService.requestsForStaff(requests.getTotalPages());
        }
        model.addAttribute("requests", requests);
        model.addAttribute("pageNumbers", Pagination.pageNumbers(requests, PAGE_LINK_WINDOW));
        model.addAttribute("adminMenu", "orderRequests");
        return "admin/order-requests";
    }

    @PostMapping("/{id}/duyet")
    public String approve(@PathVariable("id") Integer id,
                          @AuthenticationPrincipal CustomUserDetails staff,
                          RedirectAttributes redirectAttributes) {
        try {
            orderService.approveRequest(id, staff.getUserId());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã duyệt yêu cầu. Đơn đã cập nhật trạng thái, kho và tiền theo đúng nghiệp vụ.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/yeu-cau-huy";
    }

    @PostMapping("/{id}/tu-choi")
    public String reject(@PathVariable("id") Integer id,
                         @RequestParam("reason") String reason,
                         @AuthenticationPrincipal CustomUserDetails staff,
                         RedirectAttributes redirectAttributes) {
        try {
            orderService.rejectRequest(id, staff.getUserId(), reason);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã từ chối yêu cầu. Đơn giữ nguyên trạng thái, khách sẽ thấy lý do.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/yeu-cau-huy";
    }
}