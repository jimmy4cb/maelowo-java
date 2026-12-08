package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentMethod;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import com.maelowo.maelowo.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class AdminPaymentControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void requiresAdminAuthenticationForPaymentPages() throws Exception {
        mockMvc.perform(get("/admin/payments"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersAnEmptySearchResultWithoutInventingPayments() throws Exception {
        mockMvc.perform(get("/admin/payments").param("q", "unmatched-transaction-" + UUID.randomUUID()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/payments/list"))
                .andExpect(content().string(containsString("No matching payments")));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void displaysPaymentDetailsAndCountsOnlyPaidRecordsAsRevenue() throws Exception {
        String unique = UUID.randomUUID().toString();
        Customer customer = new Customer();
        customer.setFullName("Payment Test Customer " + unique);
        customer.setEmail("payment-" + unique + "@example.test");
        customer = customerRepository.saveAndFlush(customer);

        CustomerOrder order = new CustomerOrder();
        order.setReference("P-" + unique);
        order.setCustomer(customer);
        order.setStatus(OrderStatus.DELIVERED);
        order.setTotalAmount(new BigDecimal("1290.00"));
        order = orderRepository.saveAndFlush(order);

        BigDecimal priorPaidRevenue = paymentRepository.sumAmountByStatus(PaymentStatus.PAID);
        Payment paid = createPayment(order, PaymentStatus.PAID, new BigDecimal("1200.00"),
                PaymentMethod.MPESA, "TXN-" + unique);
        createPayment(order, PaymentStatus.PENDING, new BigDecimal("50.00"), PaymentMethod.CASH, null);
        createPayment(order, PaymentStatus.FAILED, new BigDecimal("10.00"), PaymentMethod.CARD, "FAILED-" + unique);
        createPayment(order, PaymentStatus.REFUNDED, new BigDecimal("30.00"), PaymentMethod.BANK_TRANSFER, "REFUND-" + unique);

        mockMvc.perform(get("/admin/payments")
                        .param("q", paid.getTransactionReference())
                        .param("status", "PAID"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/payments/list"))
                .andExpect(content().string(containsString(order.getReference())))
                .andExpect(content().string(containsString(customer.getFullName())))
                .andExpect(content().string(containsString("M-Pesa")))
                .andExpect(content().string(containsString(paid.getTransactionReference())))
                .andExpect(content().string(containsString("1200.00")));

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalRevenue",
                        priorPaidRevenue.add(new BigDecimal("1200.00"))));

        assertEquals(priorPaidRevenue.add(new BigDecimal("1200.00")),
                paymentRepository.sumAmountByStatus(PaymentStatus.PAID));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsUnknownPaymentStatusFilters() throws Exception {
        mockMvc.perform(get("/admin/payments").param("status", "UNRECOGNIZED"))
                .andExpect(status().isBadRequest());
    }

    private Payment createPayment(
            CustomerOrder order,
            PaymentStatus status,
            BigDecimal amount,
            PaymentMethod method,
            String reference) {
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setStatus(status);
        payment.setAmount(amount);
        payment.setMethod(method);
        payment.setTransactionReference(reference);
        return paymentRepository.saveAndFlush(payment);
    }
}
