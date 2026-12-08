package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.PaymentStatus;
import com.maelowo.maelowo.service.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/admin/payments")
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping
    public String payments(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status,
            Model model) {
        PaymentStatus paymentStatus = parseStatus(status);
        model.addAttribute("payments", paymentService.searchPayments(q, paymentStatus));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("paymentStatuses", PaymentStatus.values());
        return "admin/payments/list";
    }

    private PaymentStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return PaymentStatus.valueOf(status);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment status filter.", ex);
        }
    }
}
