package com.example.demo.pos.service;

import com.example.demo.pos.dto.CounterSaleForm;
import com.example.demo.pos.dto.CounterSaleResult;
import com.example.demo.pos.dto.CustomerLookupView;
import com.example.demo.pos.dto.CustomerPickerResult;
import com.example.demo.pos.dto.CustomerSuggestionView;
import com.example.demo.pos.dto.PosPriceRequest;
import com.example.demo.pos.dto.PosPriceResult;
import com.example.demo.pos.dto.PosProductView;
import com.example.demo.voucher.entity.Voucher;
import java.util.List;
import com.example.demo.order.service.OrderService;

/**
 * Nghiệp vụ BÁN HÀNG TẠI QUẦY (POS).
 *
 * Điểm quan trọng: quầy KHÔNG tự tính tiền riêng mà tái sử dụng nguyên luồng tạo đơn thủ công
 * của {@link OrderService#createManualOrder} – nhờ vậy đơn bán tại quầy vẫn:
 *   – là đơn MANUAL do admin tạo, khách có thể là khách vãng lai (user_id = NULL);
 *   – xác nhận ngay ⇒ TRỪ KHO bằng câu UPDATE có điều kiện (không thể bán quá tồn);
 *   – giảm giá bằng voucher (nếu quầy nhập) và ghi đủ lịch sử trạng thái;
 *   – thanh toán tiền mặt ⇒ đánh dấu PAID ngay, chuyển khoản ⇒ admin tích "đã nhận tiền".
 *
 * Riêng phần quầy: PHÍ GIAO HÀNG = 0 (khách xách hàng về), tiền khách đưa/tiền thừa tính ở server,
 * và khách quen được tra theo số điện thoại để gắn hoá đơn vào tài khoản của họ.
 */
public interface CounterSaleService {

    public static final int SEARCH_LIMIT = 20;

    /** Gợi ý SĐT: tối đa 8 dòng, chỉ tra khi quầy gõ từ 3 chữ số. */
    public static final int SUGGEST_LIMIT = 8;
    public static final int SUGGEST_MIN_DIGITS = 3;

    public static final String WALK_IN_NAME = "Khách lẻ tại quầy";

    public static final String WALK_IN_PHONE = "0000000000";

    /** Bảng chọn khách: 20 dòng mỗi lần, kèm tổng số khớp để báo phần bị cắt. */
    public static final int PICKER_LIMIT = 20;

    List<PosProductView> searchForPos(String keyword);

    /** Tra khách theo tên / email / SĐT (AND, khớp chứa) cho bảng chọn khách ở POS. */
    CustomerPickerResult searchCustomersForPicker(String name, String email, String phone);

    CustomerLookupView lookupCustomer(String phone);

    /** Gợi ý khách quen có SĐT CHỨA đoạn số vừa gõ (contains-match, không phải khớp đúng). */
    List<CustomerSuggestionView> suggestCustomers(String phoneFragment);

    PosPriceResult priceCart(PosPriceRequest request);

    CounterSaleResult sell(CounterSaleForm form, Integer adminUserId);
}
