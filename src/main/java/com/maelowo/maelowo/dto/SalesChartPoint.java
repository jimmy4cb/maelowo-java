package com.maelowo.maelowo.dto;

import java.math.BigDecimal;

public record SalesChartPoint(String label, BigDecimal revenue, long paymentCount, double heightPercent) {
}
