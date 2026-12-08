package com.maelowo.maelowo.service;

import com.maelowo.maelowo.dto.BestSellingProduct;
import com.maelowo.maelowo.dto.DailySalesProjection;
import com.maelowo.maelowo.dto.MonthlySalesProjection;
import com.maelowo.maelowo.dto.OrderStatusReport;
import com.maelowo.maelowo.dto.ReportsSnapshot;
import com.maelowo.maelowo.dto.SalesChartPoint;
import com.maelowo.maelowo.dto.SalesPeriodReport;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.OrderItemRepository;
import com.maelowo.maelowo.repository.PaymentRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class ReportsService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final DateTimeFormatter DAILY_LABEL =
            DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTHLY_LABEL =
            DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final PaymentRepository paymentRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;

    public ReportsService(
            PaymentRepository paymentRepository,
            CustomerOrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            ProductRepository productRepository,
            InventoryService inventoryService) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    public ReportsSnapshot buildSnapshot() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate firstChartDay = today.minusDays(6);
        LocalDate firstChartMonth = monthStart.minusMonths(5);

        List<SalesChartPoint> dailySales = buildDailySales(firstChartDay, tomorrow);
        List<SalesChartPoint> monthlySales = buildMonthlySales(firstChartMonth, monthStart.plusMonths(1));
        List<OrderStatusReport> orderStatuses = List.of(OrderStatus.values()).stream()
                .map(status -> new OrderStatusReport(
                        status,
                        orderRepository.countByStatus(status),
                        orderRepository.sumTotalAmountByStatus(status)))
                .toList();

        return new ReportsSnapshot(
                paymentRepository.sumAmountByStatus(PaymentStatus.PAID),
                summarize("Today", today, tomorrow),
                summarize("This week", weekStart, weekStart.plusWeeks(1)),
                summarize("This month", monthStart, monthStart.plusMonths(1)),
                dailySales,
                monthlySales,
                orderItemRepository.findBestSellingProductsByOrderStatus(
                        OrderStatus.DELIVERED, PageRequest.of(0, 5)),
                productRepository.count(),
                productRepository.sumStockQuantity(),
                inventoryService.getLowStockThreshold(),
                inventoryService.getLowStockProducts(),
                orderRepository.count(),
                orderStatuses);
    }

    private SalesPeriodReport summarize(String label, LocalDate start, LocalDate end) {
        LocalDateTime startInclusive = start.atStartOfDay();
        LocalDateTime endExclusive = end.atStartOfDay();
        return new SalesPeriodReport(
                label,
                paymentRepository.sumAmountByStatusBetween(
                        PaymentStatus.PAID, startInclusive, endExclusive),
                paymentRepository.countByStatusAndPaymentDateGreaterThanEqualAndPaymentDateLessThan(
                        PaymentStatus.PAID, startInclusive, endExclusive));
    }

    private List<SalesChartPoint> buildDailySales(LocalDate start, LocalDate end) {
        Map<LocalDate, DailySalesProjection> totalsByDate = paymentRepository.findPaidSalesByDay(
                        start.atStartOfDay(), end.atStartOfDay())
                .stream()
                .collect(Collectors.toMap(
                        point -> LocalDate.parse(point.getSalesDate()),
                        Function.identity()));

        List<LocalDate> dates = IntStream.range(0, (int) (end.toEpochDay() - start.toEpochDay()))
                .mapToObj(start::plusDays)
                .toList();
        BigDecimal maximumRevenue = dates.stream()
                .map(date -> revenue(totalsByDate.get(date)))
                .max(BigDecimal::compareTo)
                .orElse(ZERO);

        return dates.stream()
                .map(date -> {
                    DailySalesProjection point = totalsByDate.get(date);
                    return new SalesChartPoint(
                            DAILY_LABEL.format(date),
                            revenue(point),
                            paymentCount(point),
                            barHeight(revenue(point), maximumRevenue));
                })
                .toList();
    }

    private List<SalesChartPoint> buildMonthlySales(LocalDate start, LocalDate end) {
        Map<LocalDate, MonthlySalesProjection> totalsByMonth = paymentRepository.findPaidSalesByMonth(
                        start.atStartOfDay(), end.atStartOfDay())
                .stream()
                .collect(Collectors.toMap(
                        point -> LocalDate.parse(point.getSalesMonth() + "-01"),
                        Function.identity()));

        List<LocalDate> months = IntStream.range(0, (int) java.time.temporal.ChronoUnit.MONTHS.between(start, end))
                .mapToObj(start::plusMonths)
                .toList();
        BigDecimal maximumRevenue = months.stream()
                .map(month -> revenue(totalsByMonth.get(month)))
                .max(BigDecimal::compareTo)
                .orElse(ZERO);

        return months.stream()
                .map(month -> {
                    MonthlySalesProjection point = totalsByMonth.get(month);
                    return new SalesChartPoint(
                            MONTHLY_LABEL.format(month),
                            revenue(point),
                            paymentCount(point),
                            barHeight(revenue(point), maximumRevenue));
                })
                .toList();
    }

    private BigDecimal revenue(DailySalesProjection point) {
        return point == null || point.getRevenue() == null ? ZERO : point.getRevenue();
    }

    private BigDecimal revenue(MonthlySalesProjection point) {
        return point == null || point.getRevenue() == null ? ZERO : point.getRevenue();
    }

    private long paymentCount(DailySalesProjection point) {
        return point == null || point.getPaymentCount() == null ? 0 : point.getPaymentCount();
    }

    private long paymentCount(MonthlySalesProjection point) {
        return point == null || point.getPaymentCount() == null ? 0 : point.getPaymentCount();
    }

    private double barHeight(BigDecimal revenue, BigDecimal maximumRevenue) {
        if (maximumRevenue.signum() == 0 || revenue.signum() == 0) {
            return 0;
        }
        return revenue.multiply(BigDecimal.valueOf(100))
                .divide(maximumRevenue, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
