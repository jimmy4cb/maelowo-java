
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
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.maelowo.maelowo.repository.CustomerAccountRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.core.Authentication;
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
                    "/account/login",
                    "/account/register",
                    "/style.css",
                    "/images/**",
                    "/uploads/products/**"
                ).permitAll()
                .requestMatchers("/account/**").hasRole("CUSTOMER")
                .requestMatchers(HttpMethod.GET, "/shop", "/products/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/cart", "/checkout", "/checkout/confirmation/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/cart/items", "/cart/items/**", "/checkout").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products", "/api/products/**").permitAll()
                .requestMatchers("/admin/**", "/api/products", "/api/products/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .successHandler((request, response, authentication) -> {
                    String target = hasRole(authentication, "ADMIN") ? "/admin" : "/account";
                    response.sendRedirect(request.getContextPath() + target);
                })
                .failureHandler((request, response, exception) -> {
                    String target = "customer".equals(request.getParameter("loginType"))
                            ? "/account/login?error"
                            : "/login?error";
                    response.sendRedirect(request.getContextPath() + target);
                })
                .permitAll()
            )
            .logout(logout -> logout
                .logoutSuccessHandler((request, response, authentication) -> {
                    String target = hasRole(authentication, "CUSTOMER")
                            ? "/account/login?logout"
                            : "/login?logout";
                    response.sendRedirect(request.getContextPath() + target);
                })
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )
            .sessionManagement(session -> session
                .sessionFixation(fixation -> fixation.migrateSession())
            )
            .exceptionHandling(exception -> exception.authenticationEntryPoint((request, response, authException) -> {
                String path = request.getRequestURI().substring(request.getContextPath().length());
                String target = (path.equals("/account") || path.startsWith("/account/"))
                        ? "/account/login"
                        : "/login";
                response.sendRedirect(request.getContextPath() + target);
            }));

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService applicationUserDetailsService(
            @Value("${maelowo.admin.username:}") String configuredUsername,
            @Value("${maelowo.admin.password:}") String configuredPassword,
            PasswordEncoder passwordEncoder,
            CustomerAccountRepository accountRepository) {
        org.springframework.security.core.userdetails.UserDetails administrator = null;
        if (!StringUtils.hasText(configuredUsername) || !StringUtils.hasText(configuredPassword)) {
            log.warn("Admin login is disabled until MAELOWO_ADMIN_USERNAME and MAELOWO_ADMIN_PASSWORD are configured.");
        } else {
            if (configuredPassword.length() < 12) {
                throw new IllegalStateException("MAELOWO_ADMIN_PASSWORD must contain at least 12 characters.");
            }
            if (configuredPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("MAELOWO_ADMIN_PASSWORD must not exceed 72 UTF-8 bytes.");
            }
            administrator = User.withUsername(configuredUsername.trim())
                    .password(passwordEncoder.encode(configuredPassword))
                    .roles("ADMIN")
                    .build();
        }

        org.springframework.security.core.userdetails.UserDetails adminUser = administrator;
        return username -> {
            String normalizedUsername = username == null ? "" : username.trim();
            if (adminUser != null && adminUser.getUsername().equals(normalizedUsername)) {
                return adminUser;
            }
            return accountRepository.findByEmailIgnoreCase(normalizedUsername)
                    .map(account -> User.withUsername(account.getEmail())
                            .password(account.getPasswordHash())
                            .roles("CUSTOMER")
                            .build())
                    .orElseThrow(() -> new UsernameNotFoundException("Invalid username or password."));
        };
    }

    private static boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role));
    }
}
