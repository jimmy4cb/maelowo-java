package com.maelowo.maelowo.entity;

public enum InventoryMovementType {
    STOCK_IN("Stock in"),
    STOCK_OUT("Stock out"),
    ADJUSTMENT("Adjustment");

    private final String label;

    InventoryMovementType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
