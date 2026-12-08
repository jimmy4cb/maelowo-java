package com.maelowo.maelowo.dto;

import com.maelowo.maelowo.entity.Product;

import java.math.BigDecimal;
import java.util.List;

public record ReportsSnapshot(
        BigDecimal allTimePaidRevenue,
        SalesPeriodReport todaySales,
        SalesPeriodReport weekSales,
        SalesPeriodReport monthSales,
        List<SalesChartPoint> dailySales,
        List<SalesChartPoint> monthlySales,
        List<BestSellingProduct> bestSellingProducts,
        long productCount,
        long stockUnitCount,
        int lowStockThreshold,
        List<Product> lowStockProducts,
        long orderCount,
        List<OrderStatusReport> orderStatuses) {
}
