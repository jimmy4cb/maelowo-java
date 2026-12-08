package com.maelowo.maelowo.dto;

import java.math.BigDecimal;

public interface DailySalesProjection {
    String getSalesDate();

    BigDecimal getRevenue();

    Long getPaymentCount();
}
