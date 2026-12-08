package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.dto.AccountRegistrationForm;
import com.maelowo.maelowo.dto.CustomerAccountProfile;
import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.service.CustomerAccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

@Controller
public class CustomerAccountController {

    private final CustomerAccountService accountService;

    public CustomerAccountController(CustomerAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/account/login")
    public String login(Authentication authentication) {
        if (isCustomer(authentication)) {
            return "redirect:/account";
        }
        return "account/login";
    }

    @GetMapping("/account/register")
    public String registrationForm(
            Authentication authentication,
            Model model) {
        if (isCustomer(authentication)) {
            return "redirect:/account";
        }
        model.addAttribute("registrationForm", new AccountRegistrationForm());
        return "account/register";
    }

    @PostMapping("/account/register")
    public String register(
            @Valid @ModelAttribute("registrationForm") AccountRegistrationForm form,
            BindingResult bindingResult,
            Authentication authentication) {
        if (isCustomer(authentication)) {
            return "redirect:/account";
        }
        if (form.getPassword() != null
                && !form.getPassword().equals(form.getConfirmPassword())) {
            bindingResult.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match.");
        }
        if (form.getPassword() != null
                && form.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            bindingResult.rejectValue("password", "password.tooLong", "Password must not exceed 72 UTF-8 bytes.");
        }
        if (bindingResult.hasErrors()) {
            return "account/register";
        }

        try {
            accountService.register(form);
        } catch (CustomerAccountService.DuplicateAccountException ex) {
            bindingResult.rejectValue("email", "email.unavailable", ex.getMessage());
            return "account/register";
        } catch (CustomerAccountService.AccountRegistrationException ex) {
            bindingResult.rejectValue("password", "password.invalid", ex.getMessage());
            return "account/register";
        }
        return "redirect:/account/login?registered";
    }

    @GetMapping("/account")
    public String dashboard(Authentication authentication, Model model) {
        CustomerAccount account = accountService.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer account not found."));
        model.addAttribute("account", new CustomerAccountProfile(
                account.getEmail(),
                account.getFullName(),
                account.getPhone(),
                account.getRegisteredAt()));
        model.addAttribute("orders", accountService.getRecentOrders(account.getId()));
        return "account/dashboard";
    }

    private boolean isCustomer(Authentication authentication) {
        return authentication != null
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER"));
    }
}
