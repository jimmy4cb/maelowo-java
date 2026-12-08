package com.maelowo.maelowo.service;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Component
@SessionScope
public class ShoppingCart {

    private final Map<Long, Integer> quantitiesByProduct = new LinkedHashMap<>();

    public synchronized Map<Long, Integer> snapshot() {
        return new LinkedHashMap<>(quantitiesByProduct);
    }

    public synchronized boolean addIfAvailable(Long productId, int quantity, int availableStock) {
        long updatedQuantity = (long) quantitiesByProduct.getOrDefault(productId, 0) + quantity;
        if (updatedQuantity > availableStock) {
            return false;
        }
        quantitiesByProduct.put(productId, (int) updatedQuantity);
        return true;
    }

    public synchronized boolean setQuantityIfAvailable(Long productId, int quantity, int availableStock) {
        if (!quantitiesByProduct.containsKey(productId) || quantity > availableStock) {
            return false;
        }
        quantitiesByProduct.put(productId, quantity);
        return true;
    }

    public synchronized void remove(Long productId) {
        quantitiesByProduct.remove(productId);
    }

    public synchronized void clear() {
        quantitiesByProduct.clear();
    }

    public synchronized long getItemCount() {
        return quantitiesByProduct.values().stream().mapToLong(Integer::longValue).sum();
    }

    public synchronized <T> T executeLocked(Supplier<T> operation) {
        return operation.get();
    }
}
