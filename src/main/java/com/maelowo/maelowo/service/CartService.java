package com.maelowo.maelowo.service;

import com.maelowo.maelowo.dto.CartLine;
import com.maelowo.maelowo.dto.CartView;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Service
public class CartService {

    private final ShoppingCart cart;
    private final ProductRepository productRepository;

    public CartService(ShoppingCart cart, ProductRepository productRepository) {
        this.cart = cart;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public CartView getCartView() {
        List<CartLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int unavailableProducts = 0;

        for (Map.Entry<Long, Integer> entry : cart.snapshot().entrySet()) {
            Product product = productRepository.findByIdAndActiveTrue(entry.getKey()).orElse(null);
            if (product == null) {
                cart.remove(entry.getKey());
                unavailableProducts++;
                continue;
            }

            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            lines.add(new CartLine(
                    product.getId(),
                    product.getName(),
                    product.getSku(),
                    product.getImageUrl(),
                    product.getPrice(),
                    entry.getValue(),
                    product.getStockQuantity(),
                    lineTotal));
            total = total.add(lineTotal);
        }

        return new CartView(List.copyOf(lines), total, unavailableProducts);
    }

    @Transactional(readOnly = true)
    public void addItem(Long productId, int quantity) {
        Product product = findActiveProduct(productId);
        validateQuantity(quantity, product);
        if (!cart.addIfAvailable(productId, quantity, product.getStockQuantity())) {
            throw new CartStockException(product.getName(), product.getStockQuantity());
        }
    }

    @Transactional(readOnly = true)
    public void updateItem(Long productId, int quantity) {
        Product product = findActiveProduct(productId);
        validateQuantity(quantity, product);
        if (quantity > product.getStockQuantity()) {
            throw new CartStockException(product.getName(), product.getStockQuantity());
        }
        if (!cart.setQuantityIfAvailable(productId, quantity, product.getStockQuantity())) {
            throw new ItemNotInCartException();
        }
    }

    public void removeItem(Long productId) {
        cart.remove(productId);
    }

    public Map<Long, Integer> getItemsSnapshot() {
        return cart.snapshot();
    }

    public long getItemCount() {
        return cart.getItemCount();
    }

    public void clear() {
        cart.clear();
    }

    public <T> T executeLocked(Supplier<T> operation) {
        return cart.executeLocked(operation);
    }

    private Product findActiveProduct(Long productId) {
        return productRepository.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> new ProductUnavailableException());
    }

    private void validateQuantity(int quantity, Product product) {
        if (quantity < 1) {
            throw new CartStockException(product.getName(), product.getStockQuantity());
        }
        if (product.getStockQuantity() < 1) {
            throw new CartStockException(product.getName(), 0);
        }
    }

    public static class ProductUnavailableException extends RuntimeException {
        public ProductUnavailableException() {
            super("This product is no longer available.");
        }
    }

    public static class CartStockException extends RuntimeException {
        public CartStockException(String productName, int availableStock) {
            super(productName + " has only " + availableStock + " unit(s) available.");
        }
    }

    public static class ItemNotInCartException extends RuntimeException {
        public ItemNotInCartException() {
            super("This product is not in your cart.");
        }
    }
}
