package com.example.demo.catalog.controller;

import com.example.demo.catalog.dto.BrandForm;
import com.example.demo.catalog.dto.CategoryForm;
import com.example.demo.catalog.dto.FrameMaterialForm;
import com.example.demo.catalog.dto.ShaftMaterialForm;
import com.example.demo.catalog.entity.FrameMaterial;
import com.example.demo.catalog.dto.WeightClassForm;
import com.example.demo.catalog.entity.ShaftMaterial;
import com.example.demo.catalog.entity.Brand;
import com.example.demo.catalog.entity.Category;
import com.example.demo.catalog.entity.WeightClass;
import com.example.demo.common.exception.BusinessException;
import com.example.demo.catalog.service.AdminCatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Quản trị danh mục nền của sản phẩm:
 * – hãng sản xuất: danh sách/tìm kiếm, thêm, sửa (kèm logo), xoá mềm;
 * – loại vợt (lối chơi): danh sách/tìm kiếm, thêm, sửa, xoá mềm.
 * Mọi thao tác ghi đều theo Post-Redirect-Get + flash message; template có SweetAlert2 xác nhận.
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminCatalogController {

    private final AdminCatalogService adminCatalogService;

    // ==================== HÃNG SẢN XUẤT ====================

    @GetMapping("/thuong-hieu")
    public String brandList(@RequestParam(name = "keyword", required = false) String keyword, Model model) {
        model.addAttribute("brands", adminCatalogService.searchBrands(keyword));
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("adminMenu", "brands");
        return "admin/brands";
    }

    @GetMapping("/thuong-hieu/tao-moi")
    public String brandCreateForm(Model model) {
        prepareBrandForm(model, new BrandForm(), null);
        return "admin/brand-form";
    }

    @PostMapping("/thuong-hieu")
    public String brandCreate(@Valid @ModelAttribute("form") BrandForm form,
                              BindingResult bindingResult,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareBrandForm(model, form, null);
            return "admin/brand-form";
        }
        try {
            Brand brand = adminCatalogService.createBrand(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã thêm hãng \"" + brand.getName() + "\".");
            return "redirect:/admin/thuong-hieu";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareBrandForm(model, form, null);
            return "admin/brand-form";
        }
    }

    @GetMapping("/thuong-hieu/{id}/sua")
    public String brandEditForm(@PathVariable("id") Integer id, Model model) {
        Brand brand = adminCatalogService.requireBrand(id);
        BrandForm form = new BrandForm();
        form.setName(brand.getName());
        form.setDescription(brand.getDescription());
        prepareBrandForm(model, form, id);
        model.addAttribute("currentLogo", brand.getLogo());
        return "admin/brand-form";
    }

    @PostMapping("/thuong-hieu/{id}")
    public String brandUpdate(@PathVariable("id") Integer id,
                              @Valid @ModelAttribute("form") BrandForm form,
                              BindingResult bindingResult,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareBrandForm(model, form, id);
            model.addAttribute("currentLogo", adminCatalogService.requireBrand(id).getLogo());
            return "admin/brand-form";
        }
        try {
            Brand brand = adminCatalogService.updateBrand(id, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã cập nhật hãng \"" + brand.getName() + "\".");
            return "redirect:/admin/thuong-hieu";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareBrandForm(model, form, id);
            model.addAttribute("currentLogo", adminCatalogService.requireBrand(id).getLogo());
            return "admin/brand-form";
        }
    }

    @PostMapping("/thuong-hieu/{id}/xoa")
    public String brandDelete(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            Brand brand = adminCatalogService.deleteBrand(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã xoá hãng \"" + brand.getName() + "\" khỏi danh mục.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/thuong-hieu";
    }

    // ==================== LOẠI VỢT ====================

    @GetMapping("/loai-vot")
    public String categoryList(@RequestParam(name = "keyword", required = false) String keyword, Model model) {
        model.addAttribute("categories", adminCatalogService.searchCategories(keyword));
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("adminMenu", "categories");
        return "admin/categories";
    }

    @GetMapping("/loai-vot/tao-moi")
    public String categoryCreateForm(Model model) {
        prepareCategoryForm(model, new CategoryForm(), null);
        return "admin/category-form";
    }

    @PostMapping("/loai-vot")
    public String categoryCreate(@Valid @ModelAttribute("form") CategoryForm form,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareCategoryForm(model, form, null);
            return "admin/category-form";
        }
        try {
            Category category = adminCatalogService.createCategory(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã thêm loại vợt \"" + category.getName() + "\".");
            return "redirect:/admin/loai-vot";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareCategoryForm(model, form, null);
            return "admin/category-form";
        }
    }

    @GetMapping("/loai-vot/{id}/sua")
    public String categoryEditForm(@PathVariable("id") Integer id, Model model) {
        Category category = adminCatalogService.requireCategory(id);
        CategoryForm form = new CategoryForm();
        form.setName(category.getName());
        form.setDescription(category.getDescription());
        prepareCategoryForm(model, form, id);
        return "admin/category-form";
    }

    @PostMapping("/loai-vot/{id}")
    public String categoryUpdate(@PathVariable("id") Integer id,
                                 @Valid @ModelAttribute("form") CategoryForm form,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareCategoryForm(model, form, id);
            return "admin/category-form";
        }
        try {
            Category category = adminCatalogService.updateCategory(id, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã cập nhật loại vợt \"" + category.getName() + "\".");
            return "redirect:/admin/loai-vot";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareCategoryForm(model, form, id);
            return "admin/category-form";
        }
    }

    @PostMapping("/loai-vot/{id}/xoa")
    public String categoryDelete(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            Category category = adminCatalogService.deleteCategory(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã xoá loại vợt \"" + category.getName() + "\" khỏi danh mục.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/loai-vot";
    }

    // ==================== CÂN NẶNG VỢT ====================

    @GetMapping("/can-nang")
    public String weightList(@RequestParam(name = "keyword", required = false) String keyword, Model model) {
        model.addAttribute("weights", adminCatalogService.searchWeightClasses(keyword));
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("adminMenu", "weights");
        return "admin/weights";
    }

    @GetMapping("/can-nang/tao-moi")
    public String weightCreateForm(Model model) {
        prepareWeightForm(model, new WeightClassForm(), null);
        return "admin/weight-form";
    }

    @PostMapping("/can-nang")
    public String weightCreate(@Valid @ModelAttribute("form") WeightClassForm form,
                               BindingResult bindingResult,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareWeightForm(model, form, null);
            return "admin/weight-form";
        }
        try {
            WeightClass weight = adminCatalogService.createWeightClass(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã thêm cân nặng \"" + weight.getCode() + "\".");
            return "redirect:/admin/can-nang";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareWeightForm(model, form, null);
            return "admin/weight-form";
        }
    }

    @GetMapping("/can-nang/{id}/sua")
    public String weightEditForm(@PathVariable("id") Integer id, Model model) {
        WeightClass weight = adminCatalogService.requireWeightClass(id);
        WeightClassForm form = new WeightClassForm();
        form.setCode(weight.getCode());
        form.setWeightRange(weight.getWeightRange());
        form.setDescription(weight.getDescription());
        form.setSortOrder(weight.getSortOrder());
        prepareWeightForm(model, form, id);
        return "admin/weight-form";
    }

    @PostMapping("/can-nang/{id}")
    public String weightUpdate(@PathVariable("id") Integer id,
                               @Valid @ModelAttribute("form") WeightClassForm form,
                               BindingResult bindingResult,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareWeightForm(model, form, id);
            return "admin/weight-form";
        }
        try {
            WeightClass weight = adminCatalogService.updateWeightClass(id, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã cập nhật cân nặng \"" + weight.getCode() + "\".");
            return "redirect:/admin/can-nang";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareWeightForm(model, form, id);
            return "admin/weight-form";
        }
    }

    @PostMapping("/can-nang/{id}/xoa")
    public String weightDelete(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            WeightClass weight = adminCatalogService.deleteWeightClass(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã xoá cân nặng \"" + weight.getCode() + "\" khỏi danh mục.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/can-nang";
    }

    // ==================== CHẤT LIỆU THÂN VỢT ====================

    @GetMapping("/chat-lieu-than")
    public String shaftMaterialList(@RequestParam(name = "keyword", required = false) String keyword, Model model) {
        model.addAttribute("materials", adminCatalogService.searchShaftMaterials(keyword));
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("adminMenu", "shaftMaterials");
        return "admin/shaft-materials";
    }

    @GetMapping("/chat-lieu-than/tao-moi")
    public String shaftMaterialCreateForm(Model model) {
        prepareShaftMaterialForm(model, new ShaftMaterialForm(), null);
        return "admin/shaft-material-form";
    }

    @PostMapping("/chat-lieu-than")
    public String shaftMaterialCreate(@Valid @ModelAttribute("form") ShaftMaterialForm form,
                                      BindingResult bindingResult,
                                      Model model,
                                      RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareShaftMaterialForm(model, form, null);
            return "admin/shaft-material-form";
        }
        try {
            ShaftMaterial material = adminCatalogService.createShaftMaterial(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã thêm chất liệu \"" + material.getName() + "\".");
            return "redirect:/admin/chat-lieu-than";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareShaftMaterialForm(model, form, null);
            return "admin/shaft-material-form";
        }
    }

    @GetMapping("/chat-lieu-than/{id}/sua")
    public String shaftMaterialEditForm(@PathVariable("id") Integer id, Model model) {
        ShaftMaterial material = adminCatalogService.requireShaftMaterial(id);
        ShaftMaterialForm form = new ShaftMaterialForm();
        form.setName(material.getName());
        form.setDescription(material.getDescription());
        form.setSortOrder(material.getSortOrder());
        prepareShaftMaterialForm(model, form, id);
        return "admin/shaft-material-form";
    }

    @PostMapping("/chat-lieu-than/{id}")
    public String shaftMaterialUpdate(@PathVariable("id") Integer id,
                                      @Valid @ModelAttribute("form") ShaftMaterialForm form,
                                      BindingResult bindingResult,
                                      Model model,
                                      RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareShaftMaterialForm(model, form, id);
            return "admin/shaft-material-form";
        }
        try {
            ShaftMaterial material = adminCatalogService.updateShaftMaterial(id, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã cập nhật chất liệu \"" + material.getName() + "\".");
            return "redirect:/admin/chat-lieu-than";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareShaftMaterialForm(model, form, id);
            return "admin/shaft-material-form";
        }
    }

    @PostMapping("/chat-lieu-than/{id}/xoa")
    public String shaftMaterialDelete(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            ShaftMaterial material = adminCatalogService.deleteShaftMaterial(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã xoá chất liệu \"" + material.getName() + "\" khỏi danh mục.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/chat-lieu-than";
    }

    // ==================== DỮ LIỆU CHO FORM ====================

    // ==================== CHẤT LIỆU KHUNG VỢT ====================

    @GetMapping("/chat-lieu-khung")
    public String frameMaterialList(@RequestParam(name = "keyword", required = false) String keyword, Model model) {
        model.addAttribute("materials", adminCatalogService.searchFrameMaterials(keyword));
        model.addAttribute("keyword", keyword == null ? "" : keyword);
        model.addAttribute("adminMenu", "frameMaterials");
        return "admin/frame-materials";
    }

    @GetMapping("/chat-lieu-khung/tao-moi")
    public String frameMaterialCreateForm(Model model) {
        prepareFrameMaterialForm(model, new FrameMaterialForm(), null);
        return "admin/frame-material-form";
    }

    @PostMapping("/chat-lieu-khung")
    public String frameMaterialCreate(@Valid @ModelAttribute("form") FrameMaterialForm form,
                                      BindingResult bindingResult,
                                      Model model,
                                      RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareFrameMaterialForm(model, form, null);
            return "admin/frame-material-form";
        }
        try {
            FrameMaterial material = adminCatalogService.createFrameMaterial(form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã thêm chất liệu khung \"" + material.getName() + "\".");
            return "redirect:/admin/chat-lieu-khung";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareFrameMaterialForm(model, form, null);
            return "admin/frame-material-form";
        }
    }

    @GetMapping("/chat-lieu-khung/{id}/sua")
    public String frameMaterialEditForm(@PathVariable("id") Integer id, Model model) {
        FrameMaterial material = adminCatalogService.requireFrameMaterial(id);
        FrameMaterialForm form = new FrameMaterialForm();
        form.setName(material.getName());
        form.setDescription(material.getDescription());
        form.setSortOrder(material.getSortOrder());
        prepareFrameMaterialForm(model, form, id);
        return "admin/frame-material-form";
    }

    @PostMapping("/chat-lieu-khung/{id}")
    public String frameMaterialUpdate(@PathVariable("id") Integer id,
                                      @Valid @ModelAttribute("form") FrameMaterialForm form,
                                      BindingResult bindingResult,
                                      Model model,
                                      RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareFrameMaterialForm(model, form, id);
            return "admin/frame-material-form";
        }
        try {
            FrameMaterial material = adminCatalogService.updateFrameMaterial(id, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã cập nhật chất liệu khung \"" + material.getName() + "\".");
            return "redirect:/admin/chat-lieu-khung";
        } catch (BusinessException ex) {
            model.addAttribute("formError", ex.getMessage());
            prepareFrameMaterialForm(model, form, id);
            return "admin/frame-material-form";
        }
    }

    @PostMapping("/chat-lieu-khung/{id}/xoa")
    public String frameMaterialDelete(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            FrameMaterial material = adminCatalogService.deleteFrameMaterial(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã xoá chất liệu khung \"" + material.getName() + "\" khỏi danh mục.");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/chat-lieu-khung";
    }

    private void prepareFrameMaterialForm(Model model, FrameMaterialForm form, Integer materialId) {
        model.addAttribute("form", form);
        model.addAttribute("materialId", materialId);
        model.addAttribute("adminMenu", "frameMaterials");
    }

    private void prepareShaftMaterialForm(Model model, ShaftMaterialForm form, Integer materialId) {
        model.addAttribute("form", form);
        model.addAttribute("materialId", materialId);
        model.addAttribute("adminMenu", "shaftMaterials");
    }

    private void prepareWeightForm(Model model, WeightClassForm form, Integer weightId) {
        model.addAttribute("form", form);
        model.addAttribute("weightId", weightId);
        model.addAttribute("adminMenu", "weights");
    }

    private void prepareBrandForm(Model model, BrandForm form, Integer brandId) {
        model.addAttribute("form", form);
        model.addAttribute("brandId", brandId);
        model.addAttribute("adminMenu", "brands");
    }

    private void prepareCategoryForm(Model model, CategoryForm form, Integer categoryId) {
        model.addAttribute("form", form);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("adminMenu", "categories");
    }
}
