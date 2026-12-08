package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.entity.OrderStatus;
import com.maelowo.maelowo.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public String listOrders(@RequestParam(defaultValue = "") String q, Model model) {
        model.addAttribute("orders", orderService.searchOrders(q));
        model.addAttribute("q", q);
        return "admin/orders/list";
    }

    @GetMapping("/{id}")
    public String viewOrder(@PathVariable Long id, Model model) {
        model.addAttribute("order", findOrder(id));
        model.addAttribute("orderStatuses", OrderStatus.values());
        return "admin/orders/detail";
    }

    @PostMapping("/{id}/status")
    public String updateStatus(
            @PathVariable Long id,
            @RequestParam OrderStatus status,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        try {
            OrderService.StatusUpdateResult result = orderService.updateStatus(id, status, principal.getName());
            if (result.productsNotRestored().isEmpty()) {
                redirectAttributes.addFlashAttribute(
                        "successMessage", "Order status updated. Related inventory and pending payments were handled.");
            } else {
                redirectAttributes.addFlashAttribute(
                        "warningMessage",
                        "Order status updated, but these products could not be restocked: "
                                + String.join(", ", result.productsNotRestored()) + ".");
            }
        } catch (OrderService.OrderNotFoundException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.", ex);
        } catch (OrderService.OrderTransitionException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/orders/{id}";
        }

        return "redirect:/admin/orders/{id}";
    }

    private CustomerOrder findOrder(Long id) {
        return orderService.getOrderDetails(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
    }
}
