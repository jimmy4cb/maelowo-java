package com.maelowo.maelowo;

import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.repository.CustomerAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTests {

    @Test
    void encodesConfiguredAdministratorPasswordAndAssignsAdminRole() {
        String password = "test-only-password-123";
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        CustomerAccountRepository accountRepository = mock(CustomerAccountRepository.class);
        UserDetailsService userDetailsService = new SecurityConfig()
                .applicationUserDetailsService("test-admin", password, passwordEncoder, accountRepository);

        UserDetails administrator = userDetailsService.loadUserByUsername("test-admin");

        assertNotEquals(password, administrator.getPassword());
        assertTrue(passwordEncoder.matches(password, administrator.getPassword()));
        assertTrue(administrator.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    void loadsCustomerAccountsWithCustomerRoleAndStoredPasswordHash() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        CustomerAccountRepository accountRepository = mock(CustomerAccountRepository.class);
        String passwordHash = passwordEncoder.encode("customer-test-password");
        CustomerAccount account = new CustomerAccount();
        account.setEmail("customer@example.com");
        account.setPasswordHash(passwordHash);
        when(accountRepository.findByEmailIgnoreCase("CUSTOMER@example.com")).thenReturn(Optional.of(account));

        UserDetailsService userDetailsService = new SecurityConfig()
                .applicationUserDetailsService("", "", passwordEncoder, accountRepository);
        UserDetails customer = userDetailsService.loadUserByUsername(" CUSTOMER@example.com ");

        assertEquals("customer@example.com", customer.getUsername());
        assertEquals(passwordHash, customer.getPassword());
        assertTrue(customer.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER")));
    }

    @Test
    void rejectsPasswordsOutsideBcryptLimits() {
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        SecurityConfig securityConfig = new SecurityConfig();
        CustomerAccountRepository accountRepository = mock(CustomerAccountRepository.class);

        assertThrows(IllegalStateException.class,
                () -> securityConfig.applicationUserDetailsService(
                        "test-admin", "short", passwordEncoder, accountRepository));
        assertThrows(IllegalStateException.class,
                () -> securityConfig.applicationUserDetailsService(
                        "test-admin", "a".repeat(73), passwordEncoder, accountRepository));
    }
}
