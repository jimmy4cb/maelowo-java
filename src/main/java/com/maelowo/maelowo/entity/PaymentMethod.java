package com.maelowo.maelowo.entity;

public enum PaymentMethod {
    MPESA("M-Pesa"),
    CASH("Cash"),
    CARD("Card"),
    BANK_TRANSFER("Bank transfer"),
    MANUAL("Manual arrangement"),
    OTHER("Other");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
