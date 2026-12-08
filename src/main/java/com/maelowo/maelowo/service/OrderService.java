package com.maelowo.maelowo.service;

import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class OrderService {

    private final CustomerOrderRepository orderRepository;

    public OrderService(CustomerOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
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
    public CustomerOrder updateStatus(Long id, OrderStatus status) {
        CustomerOrder order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        order.setStatus(status);
        return orderRepository.save(order);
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
}
