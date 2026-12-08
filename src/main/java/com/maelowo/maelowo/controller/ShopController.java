package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.service.CategoryService;
import com.maelowo.maelowo.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Controller
public class ShopController {

    private static final int PAGE_SIZE = 12;
    private static final int MAX_SEARCH_LENGTH = 100;

    private final ProductService productService;
    private final CategoryService categoryService;

    public ShopController(ProductService productService, CategoryService categoryService) {
        this.productService = productService;
        this.categoryService = categoryService;
    }

    @GetMapping("/shop")
    public String shop(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "name") String sort,
            @RequestParam(defaultValue = "0") int page,
            Model model) {
        if (q.length() > MAX_SEARCH_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search text must be 100 characters or fewer.");
        }
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page number must be zero or greater.");
        }
        if ((minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid minimum and maximum price.");
        }
        if (categoryId != null && categoryService.getCategoryById(categoryId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an available category.");
        }

        Page<Product> products = productService.searchCatalogProducts(
                q, categoryId, minPrice, maxPrice, PageRequest.of(page, PAGE_SIZE, sortOrder(sort)));
        model.addAttribute("products", products);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("sort", sort);
        return "shop";
    }

    @GetMapping("/products/{id}")
    public String productDetails(@PathVariable Long id, Model model) {
        Product product = productService.getActiveProductById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        model.addAttribute("product", product);
        return "product/detail";
    }

    private Sort sortOrder(String sort) {
        return switch (sort) {
            case "name" -> Sort.by(Sort.Order.asc("name"));
            case "price-asc" -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("name"));
            case "price-desc" -> Sort.by(Sort.Order.desc("price"), Sort.Order.asc("name"));
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid product sort order.");
        };
    }
}
