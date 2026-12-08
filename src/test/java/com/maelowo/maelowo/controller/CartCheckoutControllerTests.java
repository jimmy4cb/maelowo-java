package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.InventoryMovement;
import com.maelowo.maelowo.entity.InventoryMovementType;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentMethod;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CustomerAccountRepository;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.InventoryMovementRepository;
import com.maelowo.maelowo.repository.PaymentRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class CartCheckoutControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private CustomerAccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private InventoryMovementRepository movementRepository;

    @Test
    @Transactional
    void guestCanSubmitPickupOrderWithPendingManualPaymentAndStockDeduction() throws Exception {
        Product product = createProduct(8);
        MockHttpSession session = addToCart(product, 2);
        long ordersBefore = orderRepository.count();

        mockMvc.perform(get("/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(product.getName())))
                .andExpect(content().string(containsString("KSh")));
        mockMvc.perform(get("/checkout").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Submit order")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        MvcResult result = submitCheckout(session, "Mae Customer", "+254711234567", "");
        String confirmationPath = result.getResponse().getRedirectedUrl();
        String reference = confirmationPath.substring(confirmationPath.lastIndexOf('/') + 1);
        CustomerOrder order = orderRepository.findByReferenceIgnoreCase(reference).orElseThrow();

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(new BigDecimal("250.00"), order.getTotalAmount());
        assertEquals("Mae Customer", order.getCustomer().getFullName());
        assertNull(order.getCustomer().getEmail());
        assertEquals(6, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
        assertEquals(1, order.getItems().size());

        OrderItem item = order.getItems().getFirst();
        assertEquals(product.getId(), item.getProductId());
        assertEquals(product.getName(), item.getProductName());
        assertEquals(2, item.getQuantity());

        List<Payment> payments = paymentRepository.findAllByOrder_Id(order.getId());
        assertEquals(1, payments.size());
        assertEquals(PaymentMethod.MANUAL, payments.getFirst().getMethod());
        assertEquals(PaymentStatus.PENDING, payments.getFirst().getStatus());
        assertEquals(InventoryMovementType.STOCK_OUT,
                movementRepository.findAllByProduct_IdOrderByOccurredAtDesc(product.getId()).getFirst().getType());

        mockMvc.perform(get("/checkout/confirmation/{reference}", reference))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(reference)))
                .andExpect(content().string(containsString("no payment was collected online")));

        mockMvc.perform(post("/checkout")
                        .session(session)
                        .with(csrf())
                        .param("fullName", "Mae Customer")
                        .param("phone", "+254711234567"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));
        assertEquals(ordersBefore + 1, orderRepository.count());
    }

    @Test
    @Transactional
    void signedInCheckoutUsesAccountDetailsAndAddsOrderToThatAccountsHistory() throws Exception {
        String email = "checkout-account-" + UUID.randomUUID() + "@example.com";
        CustomerAccount account = new CustomerAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode("secure-test-password-123"));
        account.setFullName("Account Profile Name");
        account.setPhone("+254700000001");
        Customer customer = new Customer();
        customer.setFullName(account.getFullName());
        customer.setEmail(email);
        customer.setPhone(account.getPhone());
        account.setCustomer(customerRepository.saveAndFlush(customer));
        accountRepository.saveAndFlush(account);

        Product product = createProduct(4);
        MockHttpSession session = addToCart(product, 1);
        mockMvc.perform(get("/checkout")
                        .session(session)
                        .with(user(email).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your account details are prefilled")));

        MvcResult result = mockMvc.perform(post("/checkout")
                        .session(session)
                        .with(user(email).roles("CUSTOMER"))
                        .with(csrf())
                        .param("fullName", "Tampered Name")
                        .param("phone", "+254700000099")
                        .param("email", "tampered@example.com"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String reference = result.getResponse().getRedirectedUrl()
                .substring(result.getResponse().getRedirectedUrl().lastIndexOf('/') + 1);
        CustomerOrder order = orderRepository.findByReferenceIgnoreCase(reference).orElseThrow();

        assertEquals(account.getId(), order.getCustomerAccount().getId());
        assertEquals(account.getCustomer().getId(), order.getCustomer().getId());
        assertEquals("Account Profile Name", order.getCustomer().getFullName());
        assertEquals(email, order.getCustomer().getEmail());
        mockMvc.perform(get("/account").with(user(email).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(reference)));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void cancellingPreDispatchOrderRestoresStockAndCancelsPendingPaymentOnce() throws Exception {
        Product product = createProduct(5);
        CustomerOrder order = createOrder(product, 2);
        assertEquals(3, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());

        mockMvc.perform(post("/admin/orders/{id}/status", order.getId())
                        .with(csrf())
                        .param("status", "CANCELLED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/orders/" + order.getId()));

        assertEquals(OrderStatus.CANCELLED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(5, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
        assertEquals(PaymentStatus.CANCELLED,
                paymentRepository.findAllByOrder_Id(order.getId()).getFirst().getStatus());

        mockMvc.perform(post("/admin/orders/{id}/status", order.getId())
                        .with(csrf())
                        .param("status", "CANCELLED"))
                .andExpect(status().is3xxRedirection());

        List<InventoryMovement> movements = movementRepository.findAllByProduct_IdOrderByOccurredAtDesc(product.getId());
        assertEquals(2, movements.size());
        assertTrue(movements.stream().anyMatch(movement -> movement.getType() == InventoryMovementType.STOCK_IN));
        assertTrue(movements.stream().anyMatch(movement -> movement.getType() == InventoryMovementType.STOCK_OUT));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void dispatchedOrderCannotBeCancelledOrRestocked() throws Exception {
        Product product = createProduct(4);
        CustomerOrder order = createOrder(product, 1);

        mockMvc.perform(post("/admin/orders/{id}/status", order.getId())
                        .with(csrf())
                        .param("status", "DISPATCHED"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/admin/orders/{id}/status", order.getId())
                        .with(csrf())
                        .param("status", "CANCELLED"))
                .andExpect(status().is3xxRedirection());

        assertEquals(OrderStatus.DISPATCHED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(3, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void paidOrderCannotBeCancelledUntilRefundIsRecorded() throws Exception {
        Product product = createProduct(6);
        CustomerOrder order = createOrder(product, 2);
        Payment payment = paymentRepository.findAllByOrder_Id(order.getId()).getFirst();
        payment.setStatus(PaymentStatus.PAID);
        paymentRepository.saveAndFlush(payment);

        mockMvc.perform(post("/admin/orders/{id}/status", order.getId())
                        .with(csrf())
                        .param("status", "CANCELLED"))
                .andExpect(status().is3xxRedirection());

        assertEquals(OrderStatus.PENDING, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(PaymentStatus.PAID,
                paymentRepository.findAllByOrder_Id(order.getId()).getFirst().getStatus());
        assertEquals(4, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
    }

    @Test
    @Transactional
    void invalidContactAndChangedStockDoNotCreateAnOrder() throws Exception {
        Product product = createProduct(3);
        MockHttpSession session = addToCart(product, 2);
        long ordersBefore = orderRepository.count();

        mockMvc.perform(post("/checkout")
                        .session(session)
                        .with(csrf())
                        .param("fullName", "Customer")
                        .param("phone", "+254711234567")
                        .param("email", "not-an-email"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Enter a valid email address.")));
        assertEquals(ordersBefore, orderRepository.count());

        product.setStockQuantity(1);
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/checkout")
                        .session(session)
                        .with(csrf())
                        .param("fullName", "Customer")
                        .param("phone", "+254711234567"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));
        assertEquals(ordersBefore, orderRepository.count());
        assertEquals(1, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
    }

    @Test
    void cartAndCheckoutMutationsRequireCsrf() throws Exception {
        mockMvc.perform(post("/cart/items").param("productId", "1").param("quantity", "1"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/checkout").param("fullName", "Customer").param("phone", "+254711234567"))
                .andExpect(status().isForbidden());
    }

    private Product createProduct(int stock) {
        Product product = new Product();
        product.setName("Checkout product " + UUID.randomUUID());
        product.setSku("CHECKOUT-" + UUID.randomUUID());
        product.setPrice(new BigDecimal("125.00"));
        product.setStockQuantity(stock);
        product.setActive(true);
        return productRepository.saveAndFlush(product);
    }

    private MockHttpSession addToCart(Product product, int quantity) throws Exception {
        MvcResult result = mockMvc.perform(post("/cart/items")
                        .with(csrf())
                        .param("productId", product.getId().toString())
                        .param("quantity", String.valueOf(quantity)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MvcResult submitCheckout(MockHttpSession session, String name, String phone, String email)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/checkout")
                        .session(session)
                        .with(csrf())
                        .param("fullName", name)
                        .param("phone", phone)
                        .param("email", email))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        assertTrue(result.getResponse().getRedirectedUrl().startsWith("/checkout/confirmation/"));
        return result;
    }

    private CustomerOrder createOrder(Product product, int quantity) throws Exception {
        MockHttpSession session = addToCart(product, quantity);
        MvcResult result = submitCheckout(session, "Order Customer", "+254700123456", "order@example.test");
        String reference = result.getResponse().getRedirectedUrl()
                .substring(result.getResponse().getRedirectedUrl().lastIndexOf('/') + 1);
        return orderRepository.findByReferenceIgnoreCase(reference).orElseThrow();
    }
}
