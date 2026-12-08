package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.service.CategoryService;
import com.maelowo.maelowo.service.ProductImageStorage;
import com.maelowo.maelowo.service.ProductService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    private static final Logger log = LoggerFactory.getLogger(AdminProductController.class);

    private final ProductService productService;
    private final CategoryService categoryService;
    private final ProductImageStorage productImageStorage;

    public AdminProductController(
            ProductService productService,
            CategoryService categoryService,
            ProductImageStorage productImageStorage) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.productImageStorage = productImageStorage;
    }

    @GetMapping
    public String listProducts(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "") String status,
            Model model) {
        Boolean active = switch (status) {
            case "" -> null;
            case "active" -> true;
            case "inactive" -> false;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid product status filter.");
        };
        model.addAttribute("products", productService.searchAdminProducts(q, categoryId, active));
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);
        return "admin/products/list";
    }

    @GetMapping("/new")
    public String newProduct(Model model) {
        ProductForm form = new ProductForm();
        form.setStockQuantity(0);
        prepareForm(model, form, "Add product", null);
        return "admin/products/form";
    }

    @GetMapping("/{id}/edit")
    public String editProduct(@PathVariable Long id, Model model) {
        Product product = findProduct(id);
        ProductForm form = toForm(product);
        prepareForm(model, form, "Edit product", product.getImageUrl());
        return "admin/products/form";
    }

    @PostMapping
    public String saveProduct(
            @Valid @ModelAttribute("productForm") ProductForm form,
            BindingResult bindingResult,
            @RequestParam(name = "image", required = false) MultipartFile image,
            Model model,
            RedirectAttributes redirectAttributes) {
        Product existing = form.getId() == null ? null : findProduct(form.getId());
        String oldImageUrl = existing == null ? null : existing.getImageUrl();

        if (form.getCategoryId() != null && categoryService.getCategoryById(form.getCategoryId()).isEmpty()) {
            bindingResult.rejectValue("categoryId", "product.category.invalid", "Choose an available category.");
        }
        if (productService.isSkuInUse(form.getSku(), form.getId())) {
            bindingResult.rejectValue("sku", "product.sku.duplicate", "That SKU is already in use.");
        }

        String uploadedImageUrl = null;
        if (image != null && !image.isEmpty()) {
            try {
                uploadedImageUrl = productImageStorage.store(image);
            } catch (IllegalArgumentException ex) {
                bindingResult.rejectValue("imageError", "product.image.invalid", ex.getMessage());
            } catch (IOException ex) {
                log.error("Could not save product image", ex);
                bindingResult.rejectValue("imageError", "product.image.storage", "The image could not be saved. Please try again.");
            }
        }

        if (bindingResult.hasErrors()) {
            deleteUploadedImageIfPresent(uploadedImageUrl);
            prepareForm(model, form, form.getId() == null ? "Add product" : "Edit product", oldImageUrl);
            return "admin/products/form";
        }

        Product product = existing == null ? new Product() : existing;
        Category category = categoryService.getCategoryById(form.getCategoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an available category."));
        product.setName(form.getName().trim());
        product.setSku(form.getSku().trim());
        product.setCategory(category);
        product.setDescription(form.getDescription());
        product.setPrice(form.getPrice());
        product.setStockQuantity(existing == null ? form.getStockQuantity() : existing.getStockQuantity());
        product.setActive(form.isActive());
        if (uploadedImageUrl != null) {
            product.setImageUrl(uploadedImageUrl);
        }

        try {
            productService.saveProduct(product);
        } catch (DataIntegrityViolationException ex) {
            deleteUploadedImageIfPresent(uploadedImageUrl);
            bindingResult.reject("product.save.conflict", "The product could not be saved. Check that the SKU is unique and try again.");
            prepareForm(model, form, form.getId() == null ? "Add product" : "Edit product", oldImageUrl);
            return "admin/products/form";
        } catch (ObjectOptimisticLockingFailureException ex) {
            deleteUploadedImageIfPresent(uploadedImageUrl);
            bindingResult.reject("product.save.concurrent", "This product changed in another session. Reload it and try again.");
            prepareForm(model, form, form.getId() == null ? "Add product" : "Edit product", oldImageUrl);
            return "admin/products/form";
        }

        if (uploadedImageUrl != null && oldImageUrl != null) {
            deleteOldImage(oldImageUrl, redirectAttributes);
        }
        redirectAttributes.addFlashAttribute("successMessage", "Product saved successfully.");
        return "redirect:/admin/products";
    }

    @PostMapping("/{id}/delete")
    public String deleteProduct(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Product product = findProduct(id);
        String imageUrl = product.getImageUrl();
        productService.deleteProduct(id);
        try {
            productImageStorage.delete(imageUrl);
        } catch (IOException ex) {
            log.error("Product {} was deleted, but its image could not be removed", id, ex);
            redirectAttributes.addFlashAttribute(
                    "warningMessage", "The product was deleted, but its uploaded image could not be removed.");
            return "redirect:/admin/products";
        }
        redirectAttributes.addFlashAttribute("successMessage", "Product deleted.");
        return "redirect:/admin/products";
    }

    private Product findProduct(Long id) {
        return productService.getProductById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private void prepareForm(Model model, ProductForm form, String title, String imageUrl) {
        model.addAttribute("productForm", form);
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("formTitle", title);
        model.addAttribute("currentImageUrl", imageUrl);
    }

    private ProductForm toForm(Product product) {
        ProductForm form = new ProductForm();
        form.setId(product.getId());
        form.setName(product.getName());
        form.setSku(product.getSku());
        form.setCategoryId(product.getCategory() == null ? null : product.getCategory().getId());
        form.setDescription(product.getDescription());
        form.setPrice(product.getPrice());
        form.setStockQuantity(product.getStockQuantity());
        form.setActive(product.isActive());
        return form;
    }

    private void deleteUploadedImageIfPresent(String imageUrl) {
        if (imageUrl == null) {
            return;
        }
        try {
            productImageStorage.delete(imageUrl);
        } catch (IOException ex) {
            log.error("Could not remove temporary product image {}", imageUrl, ex);
        }
    }

    private void deleteOldImage(String imageUrl, RedirectAttributes redirectAttributes) {
        try {
            productImageStorage.delete(imageUrl);
        } catch (IOException ex) {
            log.error("Product was saved, but old image {} could not be removed", imageUrl, ex);
            redirectAttributes.addFlashAttribute(
                    "warningMessage", "The product was saved, but its previous uploaded image could not be removed.");
        }
    }
}
