package com.example.demo.admin.dto;

import java.util.List;
import lombok.Getter;

/**
 * Dữ liệu 3 biểu đồ bổ sung của trang Tổng quan: top sản phẩm, cơ cấu thanh toán,
 * khách đăng ký mới theo tuần.
 *
 * TÁCH khỏi DashboardView vì DashboardView còn được ExcelReportService dùng để xuất báo cáo:
 * thêm trường vào đó sẽ đổi chữ ký constructor và kéo dữ liệu chỉ-để-vẽ vào đường xuất Excel.
 *
 * Dùng class + @Getter (KHÔNG phải record) giống DashboardView: SpEL/Thymeleaf đọc
 * ${charts.x} qua getter, nên không phụ thuộc việc SpEL có hiểu accessor x() của record hay không.
 *
 * Nhãn/giá trị đã gom sẵn ở Service – template chỉ in ra JS, không xử lý logic trong view
 * (đúng quy ước đã ghi ở DashboardView).
 */
@Getter
public class DashboardChartsView {

    /** Top 5 sản phẩm: tên đầy đủ + số lượng đã bán. */
    private final List<String> topProductLabels;
    private final List<Long> topProductValues;

    /** Đủ 4 phương thức thanh toán kể cả phương thức chưa có đơn nào (0). */
    private final List<String> paymentLabels;
    private final List<Long> paymentValues;

    /** Nhãn "dd/MM" của ngày đầu tuần (thứ Hai) + số khách đăng ký trong tuần đó. */
    private final List<String> signupLabels;
    private final List<Long> signupValues;

    public DashboardChartsView(List<String> topProductLabels, List<Long> topProductValues,
                               List<String> paymentLabels, List<Long> paymentValues,
                               List<String> signupLabels, List<Long> signupValues) {
        this.topProductLabels = List.copyOf(topProductLabels);
        this.topProductValues = List.copyOf(topProductValues);
        this.paymentLabels = List.copyOf(paymentLabels);
        this.paymentValues = List.copyOf(paymentValues);
        this.signupLabels = List.copyOf(signupLabels);
        this.signupValues = List.copyOf(signupValues);
    }
}