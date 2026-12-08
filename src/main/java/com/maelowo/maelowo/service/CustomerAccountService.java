package com.maelowo.maelowo.service;

import com.maelowo.maelowo.dto.AccountRegistrationForm;
import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.repository.CustomerAccountRepository;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CustomerAccountService {

    private final CustomerAccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final CustomerOrderRepository orderRepository;
    private final PasswordEncoder passwordEncoder;
    private final String administratorUsername;

    public CustomerAccountService(
            CustomerAccountRepository accountRepository,
            CustomerRepository customerRepository,
            CustomerOrderRepository orderRepository,
            PasswordEncoder passwordEncoder,
            @Value("${maelowo.admin.username:}") String administratorUsername) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.passwordEncoder = passwordEncoder;
        this.administratorUsername = administratorUsername;
    }

    @Transactional
    public CustomerAccount register(AccountRegistrationForm form) {
        String email = normalizeEmail(form.getEmail());
        if (StringUtils.hasText(administratorUsername)
                && email.equalsIgnoreCase(administratorUsername.trim())) {
            throw new DuplicateAccountException();
        }
        if (accountRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateAccountException();
        }
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new AccountRegistrationException("Passwords do not match.");
        }
        if (form.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AccountRegistrationException("Password must not exceed 72 UTF-8 bytes.");
        }

        Customer customer = new Customer();
        customer.setFullName(form.getFullName().trim());
        customer.setEmail(email);
        customer.setPhone(form.getPhone().trim());
        customer = customerRepository.saveAndFlush(customer);

        CustomerAccount account = new CustomerAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        account.setFullName(form.getFullName().trim());
        account.setPhone(form.getPhone().trim());
        account.setCustomer(customer);
        try {
            return accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateAccountException(ex);
        }
    }

    @Transactional(readOnly = true)
    public Optional<CustomerAccount> findByEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return Optional.empty();
        }
        return accountRepository.findByEmailIgnoreCase(normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> getRecentOrders(Long accountId) {
        List<CustomerOrder> recentOrders =
                orderRepository.findTop50ByCustomerAccount_IdOrderByCreatedAtDesc(accountId);
        if (recentOrders.isEmpty()) {
            return recentOrders;
        }
        List<Long> orderIds = recentOrders.stream().map(CustomerOrder::getId).toList();
        Map<Long, CustomerOrder> ordersWithItems = orderRepository.findAllByIdIn(orderIds).stream()
                .collect(Collectors.toMap(CustomerOrder::getId, Function.identity(), (first, duplicate) -> first));
        return recentOrders.stream().map(order -> ordersWithItems.get(order.getId())).toList();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static class DuplicateAccountException extends RuntimeException {
        public DuplicateAccountException() {
            super("An account cannot be created with that email address.");
        }

        public DuplicateAccountException(Throwable cause) {
            super("An account cannot be created with that email address.", cause);
        }
    }

    public static class AccountRegistrationException extends RuntimeException {
        public AccountRegistrationException(String message) {
            super(message);
        }
    }
}
