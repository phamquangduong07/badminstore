package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.ShaftMaterial;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn danh mục chất liệu thân vợt. */
public interface ShaftMaterialRepository extends JpaRepository<ShaftMaterial, Integer> {

    /** Ô chọn ở form sản phẩm: chỉ bản ghi đang dùng, theo thứ tự hiển thị rồi theo tên. */
    List<ShaftMaterial> findByDeletedFalseOrderBySortOrderAscNameAsc();

    Optional<ShaftMaterial> findByIdAndDeletedFalse(Integer id);

    /** Chống trùng tên trong các bản ghi CHƯA xoá – khớp UX_shaft_materials_name có WHERE is_deleted = 0. */
    boolean existsByNameIgnoreCaseAndDeletedFalse(String name);

    boolean existsByNameIgnoreCaseAndDeletedFalseAndIdNot(String name, Integer id);

    @Query("""
            select s from ShaftMaterial s
            where s.deleted = false
              and (:keyword is null
                   or lower(s.name) like lower(concat('%', :keyword, '%'))
                   or lower(s.description) like lower(concat('%', :keyword, '%')))
            order by s.sortOrder asc, s.name asc
            """)
    List<ShaftMaterial> search(@Param("keyword") String keyword);
}