package com.example.demo.catalog.dto;

/**
 * Kết quả áp giá theo sản phẩm. productsSkipped = sản phẩm chưa có biến thể,
 * đã xoá mềm, hoặc không biến thể nào đổi giá – báo số lượng thay vì im lặng bỏ qua.
 */
public record ProductSaleResult(int productsTouched, int variantsUpdated, int productsSkipped) {
}