package com.maelowo.maelowo.service;

import com.maelowo.maelowo.dto.CustomerSummary;
import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.repository.CustomerOrderRepository;
import com.maelowo.maelowo.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerOrderRepository orderRepository;

    public CustomerService(CustomerRepository customerRepository, CustomerOrderRepository orderRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public List<CustomerSummary> searchCustomers(String search) {
        String normalizedSearch = search == null ? "" : search.trim();
        return customerRepository.searchCustomerSummaries(normalizedSearch.isEmpty() ? null : normalizedSearch);
    }

    @Transactional(readOnly = true)
    public Optional<Customer> getCustomer(Long id) {
        return customerRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> getOrderHistory(Long customerId) {
        return orderRepository.findAllByCustomer_IdOrderByCreatedAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public long getCustomerCount() {
        return customerRepository.count();
    }

    @Transactional(readOnly = true)
    public List<Customer> getRecentCustomers() {
        return customerRepository.findTop5ByOrderByRegisteredAtDesc();
    }
}
