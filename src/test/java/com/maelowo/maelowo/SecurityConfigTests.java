package com.maelowo.maelowo;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTests {

    @Test
    void encodesConfiguredAdministratorPasswordAndAssignsAdminRole() {
        String password = "test-only-password-123";
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        UserDetailsService userDetailsService = new SecurityConfig()
                .adminUserDetailsService("test-admin", password, passwordEncoder);

        UserDetails administrator = userDetailsService.loadUserByUsername("test-admin");

        assertNotEquals(password, administrator.getPassword());
        assertTrue(passwordEncoder.matches(password, administrator.getPassword()));
        assertTrue(administrator.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
    }
}
