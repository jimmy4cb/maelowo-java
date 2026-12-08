package com.maelowo.maelowo.service;

import com.maelowo.maelowo.entity.Payment;
import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;

    public PaymentService(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Transactional(readOnly = true)
    public List<Payment> searchPayments(String search, PaymentStatus status) {
        String normalizedSearch = search == null ? "" : search.trim();
        return paymentRepository.searchPayments(normalizedSearch.isEmpty() ? null : normalizedSearch, status);
    }

    @Transactional(readOnly = true)
    public BigDecimal getPaidRevenue() {
        BigDecimal revenue = paymentRepository.sumAmountByStatus(PaymentStatus.PAID);
        return revenue == null ? BigDecimal.ZERO : revenue;
    }
}
