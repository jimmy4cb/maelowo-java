package com.maelowo.maelowo.dto;

import java.math.BigDecimal;

public interface MonthlySalesProjection {
    String getSalesMonth();

    BigDecimal getRevenue();

    Long getPaymentCount();
}
