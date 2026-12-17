package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.FrameMaterial;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn danh mục chất liệu khung vợt. */
public interface FrameMaterialRepository extends JpaRepository<FrameMaterial, Integer> {

    List<FrameMaterial> findByDeletedFalseOrderBySortOrderAscNameAsc();

    Optional<FrameMaterial> findByIdAndDeletedFalse(Integer id);

    boolean existsByNameIgnoreCaseAndDeletedFalse(String name);

    boolean existsByNameIgnoreCaseAndDeletedFalseAndIdNot(String name, Integer id);

    @Query("""
            select f from FrameMaterial f
            where f.deleted = false
              and (:keyword is null
                   or lower(f.name) like lower(concat('%', :keyword, '%'))
                   or lower(f.description) like lower(concat('%', :keyword, '%')))
            order by f.sortOrder asc, f.name asc
            """)
    List<FrameMaterial> search(@Param("keyword") String keyword);
}