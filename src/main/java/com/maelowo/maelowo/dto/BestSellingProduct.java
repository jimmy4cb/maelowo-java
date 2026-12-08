package com.maelowo.maelowo.dto;

import java.math.BigDecimal;

public record BestSellingProduct(
        String productName,
        String productSku,
        Long quantitySold,
        BigDecimal grossSales) {
}
