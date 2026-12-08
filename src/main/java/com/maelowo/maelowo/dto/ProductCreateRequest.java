package com.maelowo.maelowo.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductCreateRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 64) @Pattern(regexp = "^$|[A-Za-z0-9][A-Za-z0-9._-]{0,63}") String sku,
        @Positive Long categoryId,
        @Size(max = 1000) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
        @Size(max = 255) String imageUrl,
        @NotNull @Min(0) Integer stockQuantity,
        boolean active) {
}
