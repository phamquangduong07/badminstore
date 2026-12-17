package com.example.demo.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Form admin thêm/sửa chất liệu thân vợt. */
@Getter
@Setter
public class ShaftMaterialForm {

    @NotBlank(message = "Vui lòng nhập tên chất liệu thân vợt.")
    @Size(max = 150, message = "Tên chất liệu tối đa 150 ký tự.")
    private String name;

    @Size(max = 500, message = "Mô tả tối đa 500 ký tự.")
    private String description;

    @NotNull(message = "Vui lòng nhập thứ tự hiển thị.")
    @Min(value = 0, message = "Thứ tự hiển thị không được âm.")
    @Max(value = 999, message = "Thứ tự hiển thị tối đa 999.")
    private Integer sortOrder = 0;
}