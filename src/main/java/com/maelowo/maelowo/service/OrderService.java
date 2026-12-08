package com.maelowo.maelowo.service;

import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderItem;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.entity.StockChangeType;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class OrderService {

    private final CustomerOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryService inventoryService;

    public OrderService(
            CustomerOrderRepository orderRepository,
            PaymentRepository paymentRepository,
            InventoryService inventoryService) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.inventoryService = inventoryService;
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> searchOrders(String reference) {
        String normalizedReference = reference == null ? "" : reference.trim();
        return normalizedReference.isEmpty()
                ? orderRepository.findAllByOrderByCreatedAtDesc()
                : orderRepository.findAllByReferenceContainingIgnoreCaseOrderByCreatedAtDesc(normalizedReference);
    }

    @Transactional(readOnly = true)
    public Optional<CustomerOrder> getOrderDetails(Long id) {
        return orderRepository.findDetailsById(id);
    }

    @Transactional
    public StatusUpdateResult updateStatus(Long id, OrderStatus status, String updatedBy) {
        CustomerOrder order = orderRepository.findDetailsById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        if (status == null) {
            throw new OrderTransitionException("Select a valid order status.");
        }
        if (order.getStatus() == status) {
            return new StatusUpdateResult(order, List.of());
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new OrderTransitionException("A cancelled order cannot be reopened.");
        }
        List<String> productsNotRestored = List.of();
        if (status == OrderStatus.CANCELLED) {
            productsNotRestored = cancelOrder(order, updatedBy);
        }
        order.setStatus(status);
        return new StatusUpdateResult(orderRepository.save(order), productsNotRestored);
    }

    private List<String> cancelOrder(CustomerOrder order, String updatedBy) {
        if (order.getStatus() == OrderStatus.DISPATCHED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new OrderTransitionException("A dispatched or delivered order cannot be cancelled.");
        }

        List<Payment> payments = paymentRepository.findAllByOrder_Id(order.getId());
        if (payments.stream().anyMatch(payment -> payment.getStatus() == PaymentStatus.PAID)) {
            throw new OrderTransitionException("Record a refund before cancelling an order with a paid payment.");
        }

        List<String> productsNotRestored = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            if (item.getProductId() == null) {
                productsNotRestored.add(item.getProductName() + " (product link unavailable)");
                continue;
            }
            try {
                inventoryService.adjustStock(
                        item.getProductId(),
                        StockChangeType.STOCK_IN,
                        item.getQuantity(),
                        "Order " + order.getReference() + " cancelled.",
                        updatedBy);
            } catch (InventoryService.ProductNotFoundException ex) {
                productsNotRestored.add(item.getProductName() + " (product no longer exists)");
            } catch (InventoryService.InvalidStockChangeException ex) {
                throw new OrderTransitionException(
                        "Inventory cannot accept the returned quantity. Resolve the stock limit before cancelling.", ex);
            }
        }

        payments.stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.PENDING)
                .forEach(payment -> payment.setStatus(PaymentStatus.CANCELLED));
        return List.copyOf(productsNotRestored);
    }

    @Transactional(readOnly = true)
    public long getTotalOrderCount() {
        return orderRepository.count();
    }

    @Transactional(readOnly = true)
    public long getPendingOrderCount() {
        return orderRepository.countByStatus(OrderStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> getRecentOrders() {
        return orderRepository.findTop5ByOrderByCreatedAtDesc();
    }

    public static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException(Long id) {
            super("Order " + id + " was not found.");
        }
    }

    public static class OrderTransitionException extends RuntimeException {
        public OrderTransitionException(String message) {
            super(message);
        }

        public OrderTransitionException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public record StatusUpdateResult(CustomerOrder order, List<String> productsNotRestored) {
    }
}
