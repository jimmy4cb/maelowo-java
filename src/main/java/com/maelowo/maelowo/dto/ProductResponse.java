package com.maelowo.maelowo.dto;

import com.maelowo.maelowo.entity.Product;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        String sku,
        String categoryName,
        String description,
        BigDecimal price,
        String imageUrl,
        boolean inStock) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getCategory() == null ? null : product.getCategory().getName(),
                product.getDescription(),
                product.getPrice(),
                product.getImageUrl(),
                product.getStockQuantity() != null && product.getStockQuantity() > 0);
    }
}
