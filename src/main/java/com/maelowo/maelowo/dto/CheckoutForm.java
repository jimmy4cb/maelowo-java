package com.maelowo.maelowo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CheckoutForm {

    @NotBlank(message = "Enter your name.")
    @Size(max = 150, message = "Name must be 150 characters or fewer.")
    private String fullName;

    @NotBlank(message = "Enter a phone number so we can contact you about pickup.")
    @Size(max = 32, message = "Phone number must be 32 characters or fewer.")
    private String phone;

    @Email(message = "Enter a valid email address.")
    @Size(max = 254, message = "Email address must be 254 characters or fewer.")
    private String email;

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
