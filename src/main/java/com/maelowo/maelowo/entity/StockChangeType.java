package com.maelowo.maelowo.entity;

public enum StockChangeType {
    STOCK_IN("Add stock"),
    STOCK_OUT("Remove stock"),
    SET_STOCK("Set counted quantity");

    private final String label;

    StockChangeType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
