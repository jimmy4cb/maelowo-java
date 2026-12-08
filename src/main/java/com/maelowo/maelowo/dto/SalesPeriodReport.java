package com.maelowo.maelowo.dto;

import java.math.BigDecimal;

public record SalesPeriodReport(String label, BigDecimal revenue, long paymentCount) {
}
