package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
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
class AdminCustomerControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Test
    void requiresAdminAuthenticationForCustomerPages() throws Exception {
        mockMvc.perform(get("/admin/customers"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersAnEmptySearchResultWithoutInventingCustomers() throws Exception {
        mockMvc.perform(get("/admin/customers").param("q", "unmatched-customer-" + UUID.randomUUID()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/customers/list"))
                .andExpect(content().string(containsString("No matching customers")));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void searchesCustomerContactsAndDisplaysOrderHistoryAndDashboardCount() throws Exception {
        String unique = UUID.randomUUID().toString();
        Customer customer = new Customer();
        customer.setFullName("Mae Test Customer " + unique);
        customer.setEmail("customer-" + unique + "@example.test");
        customer.setPhone("+254701234567");
        customer = customerRepository.saveAndFlush(customer);

        CustomerOrder order = new CustomerOrder();
        order.setReference("C-" + unique);
        order.setCustomer(customer);
        order.setStatus(OrderStatus.DELIVERED);
        order.setTotalAmount(new BigDecimal("875.50"));
        order = orderRepository.saveAndFlush(order);

        mockMvc.perform(get("/admin/customers").param("q", unique.substring(0, 8)))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/customers/list"))
                .andExpect(content().string(containsString(customer.getFullName())))
                .andExpect(content().string(containsString(customer.getEmail())))
                .andExpect(content().string(containsString("+254701234567")))
                .andExpect(content().string(containsString("1")));

        mockMvc.perform(get("/admin/customers").param("q", "1234567"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(customer.getFullName())));

        mockMvc.perform(get("/admin/customers/{id}", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/customers/detail"))
                .andExpect(content().string(containsString(customer.getEmail())))
                .andExpect(content().string(containsString(order.getReference())))
                .andExpect(content().string(containsString("875.50")));

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalCustomers", customerRepository.count()))
                .andExpect(model().attribute("recentCustomers",
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.hasProperty("id", org.hamcrest.Matchers.is(customer.getId())))));

        assertEquals(1, customerRepository.searchCustomerSummaries(unique).size());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void returnsNotFoundForUnknownCustomer() throws Exception {
        mockMvc.perform(get("/admin/customers/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound());
    }
}
