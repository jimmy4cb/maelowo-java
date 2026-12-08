package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.dto.CartView;
import com.maelowo.maelowo.dto.CheckoutForm;
import com.maelowo.maelowo.entity.CustomerAccount;
import com.maelowo.maelowo.entity.CustomerOrder;
import com.maelowo.maelowo.service.CartService;
import com.maelowo.maelowo.service.CheckoutService;
import com.maelowo.maelowo.service.CustomerAccountService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CartController {

    private final CartService cartService;
    private final CheckoutService checkoutService;
    private final CustomerAccountService accountService;

    public CartController(
            CartService cartService,
            CheckoutService checkoutService,
            CustomerAccountService accountService) {
        this.cartService = cartService;
        this.checkoutService = checkoutService;
        this.accountService = accountService;
    }

    @GetMapping("/cart")
    public String viewCart(Model model) {
        CartView cartView = cartService.getCartView();
        if (cartView.unavailableProducts() > 0) {
            model.addAttribute("warningMessage", "Unavailable products were removed from your cart.");
        }
        model.addAttribute("cartView", cartView);
        model.addAttribute("cartItemCount", cartService.getItemCount());
        return "cart";
    }

    @PostMapping("/cart/items")
    public String addItem(
            @RequestParam Long productId,
            @RequestParam(defaultValue = "1") int quantity,
            RedirectAttributes redirectAttributes) {
        try {
            cartService.addItem(productId, quantity);
            redirectAttributes.addFlashAttribute("successMessage", "Product added to your cart.");
        } catch (CartService.ProductUnavailableException
                 | CartService.CartStockException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/cart/items/{productId}")
    public String updateItem(
            @PathVariable Long productId,
            @RequestParam int quantity,
            RedirectAttributes redirectAttributes) {
        try {
            cartService.updateItem(productId, quantity);
            redirectAttributes.addFlashAttribute("successMessage", "Cart quantity updated.");
        } catch (CartService.ProductUnavailableException
                 | CartService.CartStockException
                 | CartService.ItemNotInCartException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/cart/items/{productId}/remove")
    public String removeItem(@PathVariable Long productId, RedirectAttributes redirectAttributes) {
        cartService.removeItem(productId);
        redirectAttributes.addFlashAttribute("successMessage", "Product removed from your cart.");
        return "redirect:/cart";
    }

    @GetMapping("/checkout")
    public String checkout(
            Model model,
            RedirectAttributes redirectAttributes,
            Authentication authentication) {
        CartView cartView = cartService.getCartView();
        if (cartView.lines().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Add an available product before checkout.");
            return "redirect:/cart";
        }
        if (cartView.lines().stream().anyMatch(line -> line.quantity() > line.availableStock())) {
            redirectAttributes.addFlashAttribute("errorMessage", "Review changed stock quantities in your cart before checkout.");
            return "redirect:/cart";
        }
        model.addAttribute("cartView", cartView);
        model.addAttribute("cartItemCount", cartService.getItemCount());
        model.addAttribute("isCustomerAccount", isCustomer(authentication));
        model.addAttribute("checkoutForm", checkoutForm(authentication));
        return "checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(
            @Valid @ModelAttribute("checkoutForm") CheckoutForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes,
            Authentication authentication) {
        boolean customerAccount = isCustomer(authentication);
        CartView cartView = cartService.getCartView();
        if (cartView.lines().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Add an available product before checkout.");
            return "redirect:/cart";
        }
        model.addAttribute("cartItemCount", cartService.getItemCount());
        model.addAttribute("isCustomerAccount", customerAccount);
        if (bindingResult.hasErrors()) {
            model.addAttribute("cartView", cartView);
            return "checkout";
        }

        try {
            CustomerOrder order = cartService.executeLocked(() -> {
                CustomerOrder createdOrder = checkoutService.placeOrder(
                        form,
                        cartService.getItemsSnapshot(),
                        customerAccount ? authentication.getName() : null);
                cartService.clear();
                return createdOrder;
            });
            return "redirect:/checkout/confirmation/" + order.getReference();
        } catch (CheckoutService.EmptyCartException
                 | CheckoutService.InvalidCheckoutException
                 | CheckoutService.ProductUnavailableException
                 | CheckoutService.StockConflictException
                 | CheckoutService.AccountUnavailableException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (InventoryService.InsufficientStockException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ObjectOptimisticLockingFailureException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Stock changed while placing your order. Please review your cart and try again.");
        }
        return "redirect:/cart";
    }

    @GetMapping("/checkout/confirmation/{reference}")
    public String confirmation(@PathVariable String reference, Model model) {
        CustomerOrder order = checkoutService.findByReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        model.addAttribute("order", order);
        return "checkout/confirmation";
    }

    private CheckoutForm checkoutForm(Authentication authentication) {
        CheckoutForm form = new CheckoutForm();
        if (isCustomer(authentication)) {
            CustomerAccount account = accountService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Customer account not found."));
            form.setFullName(account.getFullName());
            form.setPhone(account.getPhone());
            form.setEmail(account.getEmail());
        }
        return form;
    }

    private boolean isCustomer(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER"));
    }
}
