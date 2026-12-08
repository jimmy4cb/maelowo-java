package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import com.maelowo.maelowo.repository.ProductRepository;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class AdminOrderControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void requiresAdminAuthenticationForOrderPages() throws Exception {
        mockMvc.perform(get("/admin/orders"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersOrderListEmptySearchStateWhenNoOrdersMatch() throws Exception {
        mockMvc.perform(get("/admin/orders").param("q", "unmatched-order-reference"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/orders/list"))
                .andExpect(content().string(containsString("No matching orders")));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void searchesViewsAndUpdatesOrderWithoutChangingProductStock() throws Exception {
        Customer customer = new Customer();
        customer.setFullName("Test Customer");
        customer.setEmail("customer-" + UUID.randomUUID() + "@example.test");
        customer.setPhone("+254700000000");
        customer = customerRepository.saveAndFlush(customer);

        Product product = new Product();
        product.setName("Order stock test product");
        product.setSku("ORDER-" + UUID.randomUUID());
        product.setPrice(new BigDecimal("125.00"));
        product.setStockQuantity(7);
        product = productRepository.saveAndFlush(product);

        String reference = "MW-" + UUID.randomUUID();
        CustomerOrder order = new CustomerOrder();
        order.setReference(reference);
        order.setCustomer(customer);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("250.00"));
        OrderItem item = new OrderItem();
        item.setProductName(product.getName());
        item.setProductSku(product.getSku());
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("125.00"));
        order.addItem(item);
        order = orderRepository.saveAndFlush(order);

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalOrders", orderRepository.count()))
                .andExpect(model().attribute("pendingOrders", orderRepository.countByStatus(OrderStatus.PENDING)));

        mockMvc.perform(get("/admin/orders").param("q", reference.substring(0, 7)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(reference)))
                .andExpect(content().string(containsString("Test Customer")));

        mockMvc.perform(get("/admin/orders/{id}", order.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/orders/detail"))
                .andExpect(content().string(containsString("Order stock test product")))
                .andExpect(content().string(containsString("customer-")));

        mockMvc.perform(post("/admin/orders/{id}/status", order.getId())
                        .with(csrf())
                        .param("status", "CONFIRMED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/orders/" + order.getId()));

        assertEquals(OrderStatus.CONFIRMED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(7, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsOrderStatusChangesWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/admin/orders/1/status").param("status", "CONFIRMED"))
                .andExpect(status().isForbidden());
    }
}
