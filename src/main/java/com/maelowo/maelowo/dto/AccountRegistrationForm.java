package com.maelowo.maelowo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AccountRegistrationForm {

    @NotBlank(message = "Enter your full name.")
    @Size(max = 150, message = "Name must be 150 characters or fewer.")
    private String fullName;

    @NotBlank(message = "Enter your email address.")
    @Email(message = "Enter a valid email address.")
    @Size(max = 254, message = "Email address must be 254 characters or fewer.")
    private String email;

    @NotBlank(message = "Enter your phone number.")
    @Size(max = 32, message = "Phone number must be 32 characters or fewer.")
    private String phone;

    @NotBlank(message = "Choose a password.")
    @Size(min = 12, max = 72, message = "Password must be between 12 and 72 characters.")
    private String password;

    @NotBlank(message = "Confirm your password.")
    private String confirmPassword;

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getPassword() {
        return password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }
}
