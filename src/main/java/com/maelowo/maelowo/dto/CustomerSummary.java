package com.maelowo.maelowo.dto;

import java.time.LocalDateTime;

public record CustomerSummary(
        Long id,
        String fullName,
        String email,
        String phone,
        LocalDateTime registeredAt,
        long orderCount) {
}
