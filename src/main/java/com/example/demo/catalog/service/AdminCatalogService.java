package com.example.demo.catalog.service;

import com.example.demo.catalog.dto.*;
import com.example.demo.catalog.entity.*;

import java.util.List;

/**
 * Quản trị danh mục nền của sản phẩm: hãng sản xuất (brands), loại vợt (categories) và cân nặng (weight_classes).
 *
 * Quy tắc:
 * – xoá là XOÁ MỀM (is_deleted = 1) để không phá liên kết với sản phẩm/đơn hàng cũ;
 * – không cho xoá hãng/loại đang được sản phẩm CHƯA xoá mềm sử dụng;
 * – tên không trùng trong các bản ghi chưa xoá mềm (khớp unique index có WHERE is_deleted = 0);
 * – logo hãng là tuỳ chọn, tải lên qua FileStorageService (giới hạn dung lượng + kiểm tra MIME).
 */
public interface AdminCatalogService {

    List<BrandRow> searchBrands(String keyword);

    Brand requireBrand(Integer id);

    Brand createBrand(BrandForm form);

    Brand updateBrand(Integer id, BrandForm form);

    Brand deleteBrand(Integer id);

    List<CategoryRow> searchCategories(String keyword);

    Category requireCategory(Integer id);

    Category createCategory(CategoryForm form);

    Category updateCategory(Integer id, CategoryForm form);

    Category deleteCategory(Integer id);

    // ---------- Cân nặng vợt (bảng weight_classes) ----------

    List<WeightClassRow> searchWeightClasses(String keyword);

    WeightClass requireWeightClass(Integer id);

    /** Thêm mới; nếu mã từng bị xoá mềm thì khôi phục lại với thông tin mới. */
    WeightClass createWeightClass(WeightClassForm form);

    /** Sửa; chỉ đổi được MÃ khi chưa có biến thể nào dùng mã cũ. */
    WeightClass updateWeightClass(Integer id, WeightClassForm form);

    /** Xoá mềm; chặn khi còn biến thể của sản phẩm đang bán/ẩn dùng mã này. */
    WeightClass deleteWeightClass(Integer id);

    // ---------- Chất liệu thân vợt (bảng shaft_materials) ----------

    List<ShaftMaterialRow> searchShaftMaterials(String keyword);

    ShaftMaterial requireShaftMaterial(Integer id);

    ShaftMaterial createShaftMaterial(ShaftMaterialForm form);

    /** Sửa; đổi tên thì cập nhật luôn bản sao tên trên các sản phẩm đang dùng. */
    ShaftMaterial updateShaftMaterial(Integer id, ShaftMaterialForm form);

    /** Xoá mềm; chặn khi còn sản phẩm chưa xoá mềm dùng chất liệu này. */
    ShaftMaterial deleteShaftMaterial(Integer id);

    // ---------- Chất liệu khung vợt (bảng frame_materials) ----------

    List<FrameMaterialRow> searchFrameMaterials(String keyword);

    FrameMaterial requireFrameMaterial(Integer id);

    FrameMaterial createFrameMaterial(FrameMaterialForm form);

    /** Sửa; đổi tên thì cập nhật luôn bản sao tên trên các sản phẩm đang dùng. */
    FrameMaterial updateFrameMaterial(Integer id, FrameMaterialForm form);

    FrameMaterial deleteFrameMaterial(Integer id);
}
