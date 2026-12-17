package com.example.demo.admin.service.impl;

import com.example.demo.admin.dto.DashboardChartsView;
import com.example.demo.admin.dto.DashboardView;
import com.example.demo.admin.dto.PaymentCountRow;
import com.example.demo.admin.dto.RevenueRow;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.admin.dto.StatusCountRow;
import com.example.demo.admin.dto.TopProductRow;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.user.enums.UserRole;
import com.example.demo.catalog.enums.VariantStatus;
import com.example.demo.order.repository.OrderRepository;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.admin.service.DashboardService;

/**
 * Thống kê cho trang Tổng quan của admin.
 *
 * QUY ƯỚC TÍNH (ghi rõ để khi bảo vệ giải thích được):
 * – "Doanh thu" chỉ tính đơn DELIVERED (tiền đã thu); đơn huỷ/hoàn trả không tính.
 * – "Số đơn" đếm theo ngày tạo, bỏ đơn đã huỷ (đơn hoàn trả vẫn tính vì đã từng bán).
 * – Biểu đồ gom số liệu trong Java từ danh sách dòng thô ⇒ không phụ thuộc hàm CAST ngày của SQL Server.
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    /** Chỉ đơn đã giao thành công mới được tính vào doanh thu. */
    private static final OrderStatus REVENUE_STATUS = OrderStatus.DELIVERED;

    /** Đơn đã bán (đã xác nhận trở lên) – dùng cho bảng xếp hạng sản phẩm bán chạy. */
    private static final List<OrderStatus> SOLD_STATUSES =
            List.of(OrderStatus.CONFIRMED, OrderStatus.SHIPPING, OrderStatus.DELIVERED);

    private static final int TOP_PRODUCT_LIMIT = 5;
    private static final int LOW_STOCK_LIMIT = 5;
    private static final DateTimeFormatter LABEL_FORMAT = DateTimeFormatter.ofPattern("dd/MM");

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardView load() {
        LocalDate today = LocalDate.now();
        LocalDate firstOfMonth = today.withDayOfMonth(1);
        LocalDateTime startOfToday = today.atStartOfDay();
        LocalDateTime startOfChart = today.minusDays(CHART_DAYS - 1L).atStartOfDay();

        // Lấy một lần các dòng đơn từ mốc sớm nhất cần dùng, rồi tự gom lại theo ngày.
        LocalDateTime earliest = firstOfMonth.atStartOfDay().isBefore(startOfChart)
                ? firstOfMonth.atStartOfDay() : startOfChart;
        List<RevenueRow> rows = orderRepository.findRowsSince(earliest);

        Map<LocalDate, BigDecimal> revenueByDay = new HashMap<>();
        Map<LocalDate, Long> ordersByDay = new HashMap<>();
        BigDecimal todayRevenue = BigDecimal.ZERO;
        BigDecimal monthRevenue = BigDecimal.ZERO;
        long todayOrders = 0;

        for (RevenueRow row : rows) {
            LocalDate day = row.createdAt().toLocalDate();

            if (row.orderStatus() != OrderStatus.CANCELLED) {
                ordersByDay.merge(day, 1L, Long::sum);
                if (day.equals(today)) {
                    todayOrders++;
                }
            }
            if (row.orderStatus() == REVENUE_STATUS) {
                revenueByDay.merge(day, row.totalAmount(), BigDecimal::add);
                if (!day.isBefore(firstOfMonth)) {
                    monthRevenue = monthRevenue.add(row.totalAmount());
                }
                if (day.equals(today)) {
                    todayRevenue = todayRevenue.add(row.totalAmount());
                }
            }
        }

        // Ngày nào không có đơn thì ghi 0 để biểu đồ không bị đứt đoạn
        List<String> revenueLabels = new ArrayList<>();
        List<BigDecimal> revenueValues = new ArrayList<>();
        List<Long> orderCountValues = new ArrayList<>();
        for (int i = CHART_DAYS - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            revenueLabels.add(day.format(LABEL_FORMAT));
            revenueValues.add(revenueByDay.getOrDefault(day, BigDecimal.ZERO));
            orderCountValues.add(ordersByDay.getOrDefault(day, 0L));
        }

        // Đếm đơn theo trạng thái: luôn hiện đủ 6 trạng thái (kể cả trạng thái chưa có đơn nào)
        Map<OrderStatus, Long> countsByStatus = new HashMap<>();
        for (StatusCountRow row : orderRepository.countByStatusGrouped()) {
            countsByStatus.put(row.orderStatus(), row.total());
        }
        List<String> statusLabels = new ArrayList<>();
        List<Long> statusValues = new ArrayList<>();
        for (OrderStatus status : OrderStatus.values()) {
            statusLabels.add(status.getLabel());
            statusValues.add(countsByStatus.getOrDefault(status, 0L));
        }

        List<TopProductRow> topProducts = orderRepository.findTopProducts(SOLD_STATUSES,
                PageRequest.of(0, TOP_PRODUCT_LIMIT));
        List<ProductVariant> lowStockVariants = productVariantRepository.findLowStock(
                VariantStatus.ACTIVE, LOW_STOCK_THRESHOLD, PageRequest.of(0, LOW_STOCK_LIMIT));

        return new DashboardView(
                countsByStatus.getOrDefault(OrderStatus.PENDING, 0L),
                todayOrders,
                userRepository.countByRole(UserRole.CUSTOMER),
                productRepository.countByDeletedFalseAndStatus(ProductStatus.ACTIVE),
                productVariantRepository.countByStatus(VariantStatus.ACTIVE),
                todayRevenue,
                monthRevenue,
                revenueLabels,
                revenueValues,
                orderCountValues,
                statusLabels,
                statusValues,
                topProducts,
                lowStockVariants);
    }

    /**
     * 3 biểu đồ bổ sung. Gom số liệu trong Java từ các dòng thô, cùng cách làm của load()
     * nên không phụ thuộc hàm ngày của SQL Server.
     */
    @Override
    @Transactional(readOnly = true)
    public DashboardChartsView loadCharts() {
        // 1. Top sản phẩm: dùng ĐÚNG truy vấn + giới hạn của bảng "bán chạy" bên dưới
        //    nên biểu đồ và bảng không bao giờ lệch số.
        List<TopProductRow> top = orderRepository.findTopProducts(SOLD_STATUSES,
                PageRequest.of(0, TOP_PRODUCT_LIMIT));
        List<String> topLabels = new ArrayList<>();
        List<Long> topValues = new ArrayList<>();
        for (TopProductRow row : top) {
            topLabels.add(row.productName());
            topValues.add(row.quantity() == null ? 0L : row.quantity());
        }

        // 2. Cơ cấu thanh toán: luôn hiện đủ 4 phương thức kể cả 0 để biểu đồ không nhảy màu.
        Map<PaymentMethod, Long> byMethod = new HashMap<>();
        for (PaymentCountRow row : orderRepository.countByPaymentMethodGrouped()) {
            byMethod.put(row.paymentMethod(), row.total());
        }
        List<String> paymentLabels = new ArrayList<>();
        List<Long> paymentValues = new ArrayList<>();
        for (PaymentMethod method : PaymentMethod.values()) {
            paymentLabels.add(method.getLabel());
            paymentValues.add(byMethod.getOrDefault(method, 0L));
        }

        // 3. Khách đăng ký mới theo tuần: mốc là thứ Hai, tuần hiện tại tính đến hôm nay.
        LocalDate today = LocalDate.now();
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate firstMonday = thisMonday.minusWeeks(CHART_WEEKS - 1L);
        Map<LocalDate, Long> byWeek = new HashMap<>();
        for (LocalDateTime createdAt : userRepository.findCustomerCreatedAtSince(firstMonday.atStartOfDay())) {
            LocalDate monday = createdAt.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            byWeek.merge(monday, 1L, Long::sum);
        }
        List<String> signupLabels = new ArrayList<>();
        List<Long> signupValues = new ArrayList<>();
        for (int i = CHART_WEEKS - 1; i >= 0; i--) {
            LocalDate monday = thisMonday.minusWeeks(i);
            signupLabels.add(monday.format(LABEL_FORMAT));
            signupValues.add(byWeek.getOrDefault(monday, 0L));
        }

        return new DashboardChartsView(topLabels, topValues, paymentLabels, paymentValues,
                signupLabels, signupValues);
    }

}
