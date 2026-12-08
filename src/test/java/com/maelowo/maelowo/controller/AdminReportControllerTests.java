package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.dto.ReportsSnapshot;
import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentMethod;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import com.maelowo.maelowo.repository.PaymentRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class AdminReportControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void requiresAdminAuthenticationForReports() throws Exception {
        mockMvc.perform(get("/admin/reports"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersReportsWithHonestEmptyStates() throws Exception {
        mockMvc.perform(get("/admin/reports"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/reports/index"))
                .andExpect(content().string(containsString("Daily sales")))
                .andExpect(content().string(containsString("Monthly sales")))
                .andExpect(content().string(containsString("Best-selling products")));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void reportsPaidSalesDeliveredBestSellersAndCurrentInventory() throws Exception {
        String unique = UUID.randomUUID().toString();
        Customer customer = new Customer();
        customer.setFullName("Report Customer " + unique);
        customer.setEmail("report-" + unique + "@example.test");
        customer = customerRepository.saveAndFlush(customer);

        CustomerOrder deliveredOrder = createOrder(customer, "R-" + unique, OrderStatus.DELIVERED);
        addItem(deliveredOrder, "Delivered product " + unique, "REP-" + unique, 3, "125.00");
        deliveredOrder = orderRepository.saveAndFlush(deliveredOrder);

        CustomerOrder pendingOrder = createOrder(customer, "P-" + unique, OrderStatus.PENDING);
        addItem(pendingOrder, "Pending product " + unique, "PEN-" + unique, 20, "75.00");
        orderRepository.saveAndFlush(pendingOrder);

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        LocalDate monthStart = today.withDayOfMonth(1);
        BigDecimal priorTodayPaidRevenue = paymentRepository.sumAmountByStatusBetween(
                PaymentStatus.PAID, todayStart, tomorrowStart);
        BigDecimal priorWeekPaidRevenue = paymentRepository.sumAmountByStatusBetween(
                PaymentStatus.PAID, weekStart.atStartOfDay(), weekStart.plusWeeks(1).atStartOfDay());
        BigDecimal priorMonthPaidRevenue = paymentRepository.sumAmountByStatusBetween(
                PaymentStatus.PAID, monthStart.atStartOfDay(), monthStart.plusMonths(1).atStartOfDay());
        BigDecimal priorAllTimePaidRevenue = paymentRepository.sumAmountByStatus(PaymentStatus.PAID);

        createPayment(deliveredOrder, PaymentStatus.PAID, "375.00", now, "PAID-" + unique);
        createPayment(deliveredOrder, PaymentStatus.PENDING, "125.00", now, "PENDING-" + unique);

        Product product = new Product();
        product.setName("Low-stock report product " + unique);
        product.setSku("STK-" + unique);
        product.setPrice(new BigDecimal("85.00"));
        product.setStockQuantity(0);
        productRepository.saveAndFlush(product);

        MvcResult result = mockMvc.perform(get("/admin/reports"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/reports/index"))
                .andExpect(content().string(containsString("Delivered product " + unique)))
                .andExpect(content().string(containsString("Low-stock report product " + unique)))
                .andReturn();

        ReportsSnapshot report = (ReportsSnapshot) result.getModelAndView().getModel().get("report");
        assertEquals(priorTodayPaidRevenue.add(new BigDecimal("375.00")), report.todaySales().revenue());
        assertEquals(priorWeekPaidRevenue.add(new BigDecimal("375.00")), report.weekSales().revenue());
        assertEquals(priorMonthPaidRevenue.add(new BigDecimal("375.00")), report.monthSales().revenue());
        assertTrue(report.todaySales().paymentCount() >= 1);
        assertEquals(priorAllTimePaidRevenue.add(new BigDecimal("375.00")), report.allTimePaidRevenue());
        assertEquals(7, report.dailySales().size());
        assertEquals(6, report.monthlySales().size());
        assertEquals(report.todaySales().revenue(), report.dailySales().getLast().revenue());
        assertEquals(report.monthSales().revenue(), report.monthlySales().getLast().revenue());
        assertTrue(report.bestSellingProducts().stream()
                .anyMatch(item -> item.productName().equals("Delivered product " + unique)
                        && item.quantitySold() == 3));
        assertTrue(report.bestSellingProducts().stream()
                .noneMatch(item -> item.productName().equals("Pending product " + unique)));
        assertTrue(report.lowStockProducts().stream()
                .anyMatch(lowStock -> lowStock.getName().equals("Low-stock report product " + unique)));
    }

    private CustomerOrder createOrder(Customer customer, String reference, OrderStatus status) {
        CustomerOrder order = new CustomerOrder();
        order.setReference(reference);
        order.setCustomer(customer);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("500.00"));
        return order;
    }

    private void addItem(
            CustomerOrder order,
            String name,
            String sku,
            int quantity,
            String price) {
        OrderItem item = new OrderItem();
        item.setProductName(name);
        item.setProductSku(sku);
        item.setQuantity(quantity);
        item.setUnitPrice(new BigDecimal(price));
        order.addItem(item);
    }

    private void createPayment(
            CustomerOrder order,
            PaymentStatus status,
            String amount,
            LocalDateTime paymentDate,
            String transactionReference) {
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setStatus(status);
        payment.setAmount(new BigDecimal(amount));
        payment.setMethod(PaymentMethod.MPESA);
        payment.setPaymentDate(paymentDate);
        payment.setTransactionReference(transactionReference);
        paymentRepository.saveAndFlush(payment);
    }
}
