package com.maelowo.maelowo.dto;

import com.maelowo.maelowo.entity.OrderStatus;

import java.math.BigDecimal;

public record OrderStatusReport(OrderStatus status, long orderCount, BigDecimal orderValue) {
}
