
package com.maelowo.maelowo.service;

import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.repository.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;

    public ProductService(ProductRepository productRepository, CategoryService categoryService) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public List<Product> getActiveProducts() {
        return productRepository.findByActiveTrue();
    }

    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id);
    }

    public List<Product> searchProducts(String name) {
        return productRepository.findByNameContainingIgnoreCase(name);
    }

    public List<Product> searchAdminProducts(String search, Long categoryId, Boolean active) {
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        return productRepository.searchAdminProducts(normalizedSearch, categoryId, active);
    }

    public boolean isSkuInUse(String sku, Long productId) {
        if (sku == null || sku.isBlank()) {
            return false;
        }
        return productId == null
                ? productRepository.existsBySkuIgnoreCase(sku.trim())
                : productRepository.existsBySkuIgnoreCaseAndIdNot(sku.trim(), productId);
    }

    @Transactional
    public Product saveProduct(Product product) throws DataIntegrityViolationException {
        return productRepository.saveAndFlush(product);
    }

    @Transactional
    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }

    public Optional<Category> getCategoryById(Long id) {
        return categoryService.getCategoryById(id);
    }
}
