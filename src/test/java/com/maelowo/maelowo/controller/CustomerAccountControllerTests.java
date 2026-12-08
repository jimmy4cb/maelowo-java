package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.repository.CustomerAccountRepository;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
class CustomerAccountControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerAccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    @Transactional
    void registrationStoresHashedPasswordAndSuccessfulLoginOpensAccount() throws Exception {
        String email = "Account-" + UUID.randomUUID() + "@example.com";
        String normalizedEmail = email.toLowerCase();
        String password = "secure-test-password-123";

        mockMvc.perform(get("/account/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign in")));
        mockMvc.perform(get("/account/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create your account")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(post("/account/register")
                        .with(csrf())
                        .param("fullName", "Mae Customer")
                        .param("email", email)
                        .param("phone", "+254711234567")
                        .param("password", password)
                        .param("confirmPassword", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/login?registered"));

        CustomerAccount account = accountRepository.findByEmailIgnoreCase(normalizedEmail).orElseThrow();
        assertNotEquals(password, account.getPasswordHash());
        assertTrue(passwordEncoder.matches(password, account.getPasswordHash()));

        mockMvc.perform(post("/account/register")
                        .with(csrf())
                        .param("fullName", "Duplicate Account")
                        .param("email", email.toUpperCase(Locale.ROOT))
                        .param("phone", "+254711234567")
                        .param("password", password)
                        .param("confirmPassword", password))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("An account cannot be created with that email address.")));

        mockMvc.perform(post("/account/register")
                        .with(csrf())
                        .param("fullName", "Password Mismatch")
                        .param("email", "mismatch-" + UUID.randomUUID() + "@example.com")
                        .param("phone", "+254711234567")
                        .param("password", password)
                        .param("confirmPassword", password + "different"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Passwords do not match.")));

        MockHttpSession session = new MockHttpSession();
        MvcResult login = mockMvc.perform(post("/login")
                        .with(csrf())
                        .session(session)
                        .param("loginType", "customer")
                        .param("username", normalizedEmail)
                        .param("password", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account"))
                .andReturn();

        mockMvc.perform(get("/account").session((MockHttpSession) login.getRequest().getSession(false)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mae Customer")))
                .andExpect(content().string(containsString(normalizedEmail)));
    }

    @Test
    @Transactional
    void accountHistoryShowsOnlyOrdersLinkedToTheSignedInAccount() throws Exception {
        CustomerAccount signedInAccount = createAccount("history-owner-" + UUID.randomUUID() + "@example.com");
        CustomerAccount otherAccount = createAccount("other-owner-" + UUID.randomUUID() + "@example.com");
        CustomerOrder ownOrder = createOrder(signedInAccount, "MLW-" + UUID.randomUUID());
        createOrder(otherAccount, "MLW-" + UUID.randomUUID());
        String guestOrderReference = "MLW-" + UUID.randomUUID();
        CustomerOrder guestOrder = new CustomerOrder();
        guestOrder.setReference(guestOrderReference);
        guestOrder.setCustomer(signedInAccount.getCustomer());
        guestOrder.setStatus(OrderStatus.PENDING);
        guestOrder.setTotalAmount(new BigDecimal("25.00"));
        orderRepository.saveAndFlush(guestOrder);

        mockMvc.perform(get("/account").with(user(signedInAccount.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(ownOrder.getReference())))
                .andExpect(content().string(containsString("Account history product")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(guestOrderReference))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(otherAccount.getEmail()))));
    }

    @Test
    void administratorCannotOpenCustomerAccountPagesAndAccountRegistrationRequiresCsrf() throws Exception {
        mockMvc.perform(get("/account"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/login"));

        mockMvc.perform(get("/account").with(user("test-admin").roles("ADMIN")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/account/register")
                        .param("fullName", "Customer")
                        .param("email", "csrf-check@example.com")
                        .param("phone", "+254711234567")
                        .param("password", "secure-test-password-123")
                        .param("confirmPassword", "secure-test-password-123"))
                .andExpect(status().isForbidden());
    }

    @Test
    void configuredAdministratorLoginStillRedirectsToAdminAndCustomerFailuresStayOnAccountLogin()
            throws Exception {
        assertTrue(passwordEncoder.matches(
                "local-test-password-123",
                userDetailsService.loadUserByUsername("test-admin").getPassword()));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "test-admin")
                        .param("password", "local-test-password-123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("loginType", "customer")
                        .param("username", "unknown@example.com")
                        .param("password", "incorrect"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/account/login?error"));
    }

    private CustomerAccount createAccount(String email) {
        Customer customer = new Customer();
        customer.setFullName("Account Owner");
        customer.setEmail(email);
        customer.setPhone("+254711234567");
        customer = customerRepository.saveAndFlush(customer);

        CustomerAccount account = new CustomerAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode("secure-test-password-123"));
        account.setFullName("Account Owner");
        account.setPhone("+254711234567");
        account.setCustomer(customer);
        return accountRepository.saveAndFlush(account);
    }

    private CustomerOrder createOrder(CustomerAccount account, String reference) {
        CustomerOrder order = new CustomerOrder();
        order.setReference(reference);
        order.setCustomer(account.getCustomer());
        order.setCustomerAccount(account);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(new BigDecimal("125.00"));
        OrderItem item = new OrderItem();
        item.setProductName("Account history product");
        item.setProductSku("ACCOUNT-HISTORY");
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("125.00"));
        order.addItem(item);
        return orderRepository.saveAndFlush(order);
    }
}
