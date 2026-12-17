package com.example.demo.user.repository;

import com.example.demo.user.entity.User;
import com.example.demo.user.enums.UserRole;
import com.example.demo.user.enums.UserStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn tài khoản người dùng. */
public interface UserRepository extends JpaRepository<User, Integer> {

    /** Cột email có collation Vietnamese_100_CI_AS nên tìm không phân biệt hoa/thường. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Integer id);

    /**
     * Danh sách tài khoản cho trang quản trị: lọc theo vai trò/trạng thái và tìm theo
     * họ tên, email hoặc số điện thoại. Sắp xếp tài khoản mới tạo lên trước.
     */
    @Query(value = """
            select u from User u
            where (:role is null or u.role = :role)
              and (:status is null or u.status = :status)
              and (:keyword is null
                   or lower(u.fullName) like lower(concat('%', :keyword, '%'))
                   or lower(u.email) like lower(concat('%', :keyword, '%'))
                   or u.phone like concat('%', :keyword, '%'))
            order by u.createdAt desc, u.id desc
            """,
            countQuery = """
            select count(u) from User u
            where (:role is null or u.role = :role)
              and (:status is null or u.status = :status)
              and (:keyword is null
                   or lower(u.fullName) like lower(concat('%', :keyword, '%'))
                   or lower(u.email) like lower(concat('%', :keyword, '%'))
                   or u.phone like concat('%', :keyword, '%'))
            """)
    Page<User> searchForAdmin(@Param("role") UserRole role,
                              @Param("status") UserStatus status,
                              @Param("keyword") String keyword,
                              Pageable pageable);

    List<User> findByRoleOrderByCreatedAtDesc(UserRole role);

    /** Tra khách quen theo số điện thoại (màn bán hàng tại quầy + gắn đơn với tài khoản khách). */
    Optional<User> findFirstByPhoneOrderByIdAsc(String phone);

    /**
     * Gợi ý khách quen khi quầy gõ vài số đầu: khớp CHỨA, không cần đúng cả số.
     * Chỉ tài khoản CUSTOMER đang ACTIVE – không mời tài khoản bị khoá hay ADMIN/STAFF
     * vào hoá đơn bán lẻ.
     */
    @Query("""
            select u from User u
            where u.status = com.example.demo.user.enums.UserStatus.ACTIVE
              and u.role = com.example.demo.user.enums.UserRole.CUSTOMER
              and u.phone is not null
              and u.phone like concat('%', :fragment, '%')
            order by u.phone asc, u.id asc
            """)
    List<User> suggestCustomersByPhone(@Param("fragment") String fragment, Pageable pageable);

    /** Số tài khoản theo vai trò (dashboard admin). */
    long countByRole(UserRole role);

    /** Đếm ADMIN đang hoạt động – dùng để chặn thao tác làm mất quản trị viên cuối cùng. */
    long countByRoleAndStatus(UserRole role, UserStatus status);

    /**
     * Mốc tạo tài khoản CUSTOMER kể từ một thời điểm – Service gom theo tuần để vẽ biểu đồ.
     * Không lọc theo status: tài khoản bị khoá sau này vẫn là một lượt đăng ký đã xảy ra.
     * Chỉ CUSTOMER, khớp cách đếm totalCustomers trên thẻ số liệu.
     */
    @Query("""
            select u.createdAt from User u
            where u.role = com.example.demo.user.enums.UserRole.CUSTOMER
              and u.createdAt >= :from
            order by u.createdAt asc
            """)
    List<LocalDateTime> findCustomerCreatedAtSince(@Param("from") LocalDateTime from);

    /**
     * Bảng chọn khách ở POS: AND ba ô lọc, mỗi ô khớp CHỨA, ô null thì bỏ qua.
     * Chỉ CUSTOMER đang ACTIVE – không mời ADMIN/STAFF hay tài khoản bị khoá
     * vào hoá đơn bán lẻ. Không bắt buộc có SĐT: khách quên số vẫn tìm được
     * bằng tên/email (đó là lý do bảng này tồn tại bên cạnh gợi ý theo số).
     */
    @Query("""
            select u from User u
            where u.status = com.example.demo.user.enums.UserStatus.ACTIVE
              and u.role = com.example.demo.user.enums.UserRole.CUSTOMER
              and (:name is null or lower(u.fullName) like lower(concat('%', :name, '%')))
              and (:email is null or lower(u.email) like lower(concat('%', :email, '%')))
              and (:phone is null or u.phone like concat('%', :phone, '%'))
            order by u.fullName asc, u.id asc
            """)
    Page<User> searchCustomersForPicker(@Param("name") String name,
                                        @Param("email") String email,
                                        @Param("phone") String phone,
                                        Pageable pageable);
}
