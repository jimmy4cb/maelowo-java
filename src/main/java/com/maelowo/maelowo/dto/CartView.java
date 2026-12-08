package com.maelowo.maelowo.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartView(List<CartLine> lines, BigDecimal total, int unavailableProducts) {
}
