
package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.service.OrderService;
import com.maelowo.maelowo.service.CustomerService;
import com.maelowo.maelowo.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminController {

    private final ProductService productService;
    private final OrderService orderService;
    private final CustomerService customerService;

    public AdminController(
            ProductService productService,
            OrderService orderService,
            CustomerService customerService) {
        this.productService = productService;
        this.orderService = orderService;
        this.customerService = customerService;
    }

    @GetMapping("/admin")
    public String adminDashboard(Model model) {
        model.addAttribute("totalProducts", productService.getAllProducts().size());
        model.addAttribute("totalOrders", orderService.getTotalOrderCount());
        model.addAttribute("pendingOrders", orderService.getPendingOrderCount());
        model.addAttribute("recentOrders", orderService.getRecentOrders());
        model.addAttribute("totalCustomers", customerService.getCustomerCount());
        model.addAttribute("recentCustomers", customerService.getRecentCustomers());
        return "admin";
    }
}
