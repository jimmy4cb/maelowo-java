package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.entity.StockChangeType;
import com.maelowo.maelowo.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/inventory")
public class AdminInventoryController {

    private final InventoryService inventoryService;

    public AdminInventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public String inventory(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            Model model) {
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inventory history page must not be negative.");
        }
        model.addAttribute("products", inventoryService.searchInventoryProducts(q));
        model.addAttribute("lowStockProducts", inventoryService.getLowStockProducts());
        model.addAttribute("movementPage", inventoryService.getMovementHistory(page));
        model.addAttribute("lowStockThreshold", inventoryService.getLowStockThreshold());
        model.addAttribute("q", q);
        return "admin/inventory/list";
    }

    @GetMapping("/{productId}/adjust")
    public String adjustProductStock(@PathVariable Long productId, Model model) {
        Product product = findProduct(productId);
        StockAdjustmentForm form = new StockAdjustmentForm();
        form.setType(StockChangeType.STOCK_IN);
        form.setQuantity(1);
        prepareAdjustmentForm(model, product, form);
        return "admin/inventory/adjust";
    }

    @PostMapping("/{productId}/adjust")
    public String saveStockAdjustment(
            @PathVariable Long productId,
            @Valid @ModelAttribute("adjustmentForm") StockAdjustmentForm form,
            BindingResult bindingResult,
            Model model,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        Product product = findProduct(productId);
        if (form.getType() != null
                && form.getType() != StockChangeType.SET_STOCK
                && form.getQuantity() != null
                && form.getQuantity() == 0) {
            bindingResult.rejectValue("quantity", "inventory.quantity.zero", "Enter a quantity greater than zero.");
        }
        if (bindingResult.hasErrors()) {
            prepareAdjustmentForm(model, product, form);
            return "admin/inventory/adjust";
        }

        try {
            inventoryService.adjustStock(
                    productId,
                    form.getType(),
                    form.getQuantity(),
                    form.getReason(),
                    authentication.getName());
        } catch (InventoryService.ProductNotFoundException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.", ex);
        } catch (InventoryService.InsufficientStockException ex) {
            bindingResult.rejectValue("quantity", "inventory.stock.insufficient", ex.getMessage());
            prepareAdjustmentForm(model, product, form);
            return "admin/inventory/adjust";
        } catch (InventoryService.InvalidStockChangeException ex) {
            bindingResult.rejectValue("quantity", "inventory.stock.invalid", ex.getMessage());
            prepareAdjustmentForm(model, product, form);
            return "admin/inventory/adjust";
        } catch (ObjectOptimisticLockingFailureException ex) {
            bindingResult.reject("inventory.stock.concurrent", "Stock changed during this update. Reload the page and try again.");
            prepareAdjustmentForm(model, findProduct(productId), form);
            return "admin/inventory/adjust";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Inventory updated and movement recorded.");
        return "redirect:/admin/inventory";
    }

    private Product findProduct(Long productId) {
        return inventoryService.getProduct(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private void prepareAdjustmentForm(Model model, Product product, StockAdjustmentForm form) {
        model.addAttribute("product", product);
        model.addAttribute("adjustmentForm", form);
        model.addAttribute("changeTypes", StockChangeType.values());
    }
}
