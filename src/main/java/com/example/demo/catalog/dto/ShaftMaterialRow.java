package com.example.demo.catalog.dto;

import com.example.demo.catalog.entity.ShaftMaterial;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Một dòng trong bảng quản lý chất liệu thân vợt: chất liệu + số sản phẩm đang dùng. */
@Getter
@RequiredArgsConstructor
public class ShaftMaterialRow {

    private final ShaftMaterial shaftMaterial;
    private final long productCount;
}