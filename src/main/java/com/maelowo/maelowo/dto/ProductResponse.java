package com.maelowo.maelowo.dto;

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
}
