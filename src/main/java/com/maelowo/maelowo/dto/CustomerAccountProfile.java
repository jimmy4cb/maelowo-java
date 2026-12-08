package com.maelowo.maelowo.dto;

import java.time.LocalDateTime;

public record CustomerAccountProfile(
        String email,
        String fullName,
        String phone,
        LocalDateTime registeredAt) {
}
