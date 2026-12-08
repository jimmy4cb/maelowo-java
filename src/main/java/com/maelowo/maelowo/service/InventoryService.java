package com.maelowo.maelowo.service;

import com.maelowo.maelowo.entity.InventoryMovement;
import com.maelowo.maelowo.entity.InventoryMovementType;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.entity.StockChangeType;
import com.maelowo.maelowo.repository.InventoryMovementRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import org.springframework.util.StringUtils;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final InventoryMovementRepository movementRepository;
    private final int lowStockThreshold;

    public InventoryService(
            ProductRepository productRepository,
            InventoryMovementRepository movementRepository,
            @Value("${maelowo.inventory.low-stock-threshold:5}") int lowStockThreshold) {
        if (lowStockThreshold < 0) {
            throw new IllegalStateException("maelowo.inventory.low-stock-threshold must be zero or greater.");
        }
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.lowStockThreshold = lowStockThreshold;
    }

    @Transactional(readOnly = true)
    public List<Product> searchInventoryProducts(String search) {
        String normalizedSearch = search == null ? "" : search.trim();
        return productRepository.searchInventoryProducts(normalizedSearch.isEmpty() ? null : normalizedSearch);
    }

    @Transactional(readOnly = true)
    public List<Product> getLowStockProducts() {
        return productRepository.findByStockQuantityLessThanEqualOrderByStockQuantityAscNameAsc(lowStockThreshold);
    }

    @Transactional(readOnly = true)
    public Page<InventoryMovement> getMovementHistory(int page) {
        return movementRepository.findAll(PageRequest.of(page, 25, Sort.by(Sort.Direction.DESC, "occurredAt")));
    }

    @Transactional(readOnly = true)
    public Optional<Product> getProduct(Long id) {
        return productRepository.findById(id);
    }

    public int getLowStockThreshold() {
        return lowStockThreshold;
    }

    @Transactional
    public InventoryMovement adjustStock(
            Long productId,
            StockChangeType changeType,
            int quantity,
            String reason,
            String performedBy) {
        if (changeType == null
                || quantity < 0
                || (changeType != StockChangeType.SET_STOCK && quantity == 0)) {
            throw new InvalidStockChangeException("Enter a valid stock change quantity and type.");
        }
        if (!StringUtils.hasText(reason) || reason.trim().length() > 255) {
            throw new InvalidStockChangeException("Enter a reason of 255 characters or fewer.");
        }
        if (!StringUtils.hasText(performedBy) || performedBy.length() > 255) {
            throw new InvalidStockChangeException("The administrator identity is invalid.");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        int stockBefore = product.getStockQuantity();
        int stockAfter = switch (changeType) {
            case STOCK_IN -> {
                long updatedQuantity = (long) stockBefore + quantity;
                if (updatedQuantity > Integer.MAX_VALUE) {
                    throw new InvalidStockChangeException("The resulting stock quantity is too large.");
                }
                yield (int) updatedQuantity;
            }
            case STOCK_OUT -> {
                if (quantity > stockBefore) {
                    throw new InsufficientStockException(stockBefore);
                }
                yield stockBefore - quantity;
            }
            case SET_STOCK -> quantity;
        };

        if (stockAfter == stockBefore) {
            throw new InvalidStockChangeException("The selected adjustment would not change the current stock.");
        }

        product.setStockQuantity(stockAfter);
        productRepository.saveAndFlush(product);

        InventoryMovement movement = new InventoryMovement();
        movement.setProduct(product);
        movement.setProductName(product.getName());
        movement.setProductSku(product.getSku());
        movement.setType(toMovementType(changeType));
        movement.setQuantityChange(stockAfter - stockBefore);
        movement.setStockBefore(stockBefore);
        movement.setStockAfter(stockAfter);
        movement.setReason(reason.trim());
        movement.setPerformedBy(performedBy.trim());
        return movementRepository.saveAndFlush(movement);
    }

    private InventoryMovementType toMovementType(StockChangeType changeType) {
        return switch (changeType) {
            case STOCK_IN -> InventoryMovementType.STOCK_IN;
            case STOCK_OUT -> InventoryMovementType.STOCK_OUT;
            case SET_STOCK -> InventoryMovementType.ADJUSTMENT;
        };
    }

    public static class ProductNotFoundException extends RuntimeException {
        public ProductNotFoundException(Long id) {
            super("Product " + id + " was not found.");
        }
    }

    public static class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(int availableQuantity) {
            super("Only " + availableQuantity + " units are available.");
        }
    }

    public static class InvalidStockChangeException extends RuntimeException {
        public InvalidStockChangeException(String message) {
            super(message);
        }
    }
}
