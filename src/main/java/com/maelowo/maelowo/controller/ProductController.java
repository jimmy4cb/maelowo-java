
package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.dto.ProductCreateRequest;
import com.maelowo.maelowo.dto.ProductResponse;
import com.maelowo.maelowo.dto.ProductUpdateRequest;
import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.service.CategoryService;
import com.maelowo.maelowo.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final CategoryService categoryService;

    public ProductController(ProductService productService, CategoryService categoryService) {
        this.productService = productService;
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<ProductResponse> getAllProducts() {
        return productService.getActiveProductResponses();
    }

    @GetMapping("/{id}")
    public ProductResponse getProductById(@PathVariable Long id) {
        return productService.getActiveProductResponseById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse addProduct(@Valid @RequestBody ProductCreateRequest request) {
        Product product = new Product();
        product.setName(request.name().trim());
        product.setSku(normalizeSku(request.sku()));
        product.setCategory(resolveCategory(request.categoryId()));
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setImageUrl(request.imageUrl());
        product.setStockQuantity(request.stockQuantity());
        product.setActive(request.active());

        try {
            Product savedProduct = productService.saveProduct(product);
            return productService.getProductResponseById(savedProduct.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR, "The saved product response could not be loaded."));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The product conflicts with an existing record.", ex);
        }
    }

    @PutMapping("/{id}")
    public ProductResponse updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request) {

        Product existingProduct = productService.getProductById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));

        existingProduct.setName(request.name().trim());
        existingProduct.setDescription(request.description());
        existingProduct.setPrice(request.price());
        existingProduct.setImageUrl(request.imageUrl());
        existingProduct.setActive(request.active());

        try {
            Product savedProduct = productService.saveProduct(existingProduct);
            return productService.getProductResponseById(savedProduct.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR, "The saved product response could not be loaded."));
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "The product changed in another session. Reload it and retry.", ex);
        }
    }

    private Category resolveCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryService.getCategoryById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "The selected category does not exist."));
    }

    private String normalizeSku(String sku) {
        if (sku == null || sku.isBlank()) {
            return null;
        }
        return sku.trim();
    }
}
