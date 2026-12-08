
package com.maelowo.maelowo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/",
                    "/login",
                    "/style.css",
                    "/images/**",
                    "/uploads/products/**"
                ).permitAll()
                .requestMatchers(HttpMethod.GET, "/shop", "/products/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/cart", "/checkout", "/checkout/confirmation/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/cart/items", "/cart/items/**", "/checkout").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products", "/api/products/**").permitAll()
                .requestMatchers("/admin/**", "/api/products", "/api/products/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/admin", true)
                .failureUrl("/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )
            .sessionManagement(session -> session
                .sessionFixation(fixation -> fixation.migrateSession())
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService adminUserDetailsService(
            @Value("${maelowo.admin.username:}") String configuredUsername,
            @Value("${maelowo.admin.password:}") String configuredPassword,
            PasswordEncoder passwordEncoder) {
        if (!StringUtils.hasText(configuredUsername) || !StringUtils.hasText(configuredPassword)) {
            log.warn("Admin login is disabled until MAELOWO_ADMIN_USERNAME and MAELOWO_ADMIN_PASSWORD are configured.");
            return new InMemoryUserDetailsManager();
        }
        if (configuredPassword.length() < 12) {
            throw new IllegalStateException("MAELOWO_ADMIN_PASSWORD must contain at least 12 characters.");
        }
        if (configuredPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("MAELOWO_ADMIN_PASSWORD must not exceed 72 UTF-8 bytes.");
        }

        return new InMemoryUserDetailsManager(User.withUsername(configuredUsername.trim())
                .password(passwordEncoder.encode(configuredPassword))
                .roles("ADMIN")
                .build());
    }
}
