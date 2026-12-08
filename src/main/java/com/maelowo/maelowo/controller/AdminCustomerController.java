package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Customer;
import com.maelowo.maelowo.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/admin/customers")
public class AdminCustomerController {

    private final CustomerService customerService;

    public AdminCustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public String listCustomers(@RequestParam(defaultValue = "") String q, Model model) {
        model.addAttribute("customers", customerService.searchCustomers(q));
        model.addAttribute("q", q);
        return "admin/customers/list";
    }

    @GetMapping("/{id}")
    public String viewCustomer(@PathVariable Long id, Model model) {
        Customer customer = customerService.getCustomer(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found."));
        model.addAttribute("customer", customer);
        model.addAttribute("orders", customerService.getOrderHistory(id));
        return "admin/customers/detail";
    }
}
