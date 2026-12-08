
package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.service.OrderService;
import com.maelowo.maelowo.service.CustomerService;
import com.maelowo.maelowo.service.InventoryService;
import com.maelowo.maelowo.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminController {

    private final ProductService productService;
    private final OrderService orderService;
    private final CustomerService customerService;
    private final InventoryService inventoryService;

    public AdminController(
            ProductService productService,
            OrderService orderService,
            CustomerService customerService,
            InventoryService inventoryService) {
        this.productService = productService;
        this.orderService = orderService;
        this.customerService = customerService;
        this.inventoryService = inventoryService;
    }

    @GetMapping("/admin")
    public String adminDashboard(Model model) {
        model.addAttribute("totalProducts", productService.getAllProducts().size());
        model.addAttribute("totalOrders", orderService.getTotalOrderCount());
        model.addAttribute("pendingOrders", orderService.getPendingOrderCount());
        model.addAttribute("recentOrders", orderService.getRecentOrders());
        model.addAttribute("totalCustomers", customerService.getCustomerCount());
        model.addAttribute("recentCustomers", customerService.getRecentCustomers());
        model.addAttribute("lowStockProducts", inventoryService.getLowStockProducts());
        return "admin";
    }
}
