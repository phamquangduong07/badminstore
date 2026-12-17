package com.example.demo.catalog.dto;

import com.example.demo.catalog.entity.FrameMaterial;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Một dòng trong bảng quản lý chất liệu khung: chất liệu + số sản phẩm đang dùng. */
@Getter
@RequiredArgsConstructor
public class FrameMaterialRow {

    private final FrameMaterial frameMaterial;
    private final long productCount;
}