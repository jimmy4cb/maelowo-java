package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.StockChangeType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class StockAdjustmentForm {

    @NotNull
    private StockChangeType type;

    @NotNull
    @Min(0)
    @Max(1_000_000)
    private Integer quantity;

    @NotBlank
    @Size(max = 255)
    private String reason;

    public StockChangeType getType() {
        return type;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public String getReason() {
        return reason;
    }

    public void setType(StockChangeType type) {
        this.type = type;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
