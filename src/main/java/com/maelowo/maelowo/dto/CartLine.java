package com.maelowo.maelowo.dto;

import java.math.BigDecimal;

public record CartLine(
        Long productId,
        String productName,
        String productSku,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        int availableStock,
        BigDecimal lineTotal) {
}
