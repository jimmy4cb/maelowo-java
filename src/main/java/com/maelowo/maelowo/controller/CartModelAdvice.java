package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.service.CartService;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(assignableTypes = {HomeController.class, ShopController.class, CartController.class})
public class CartModelAdvice {

    private final CartService cartService;

    public CartModelAdvice(CartService cartService) {
        this.cartService = cartService;
    }

    @ModelAttribute
    public void addCartCount(Model model) {
        model.addAttribute("cartItemCount", cartService.getItemCount());
    }
}
