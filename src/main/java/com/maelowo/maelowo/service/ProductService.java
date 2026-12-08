
package com.maelowo.maelowo.service;

import com.maelowo.maelowo.dto.ProductResponse;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.entity.InventoryMovement;
import com.maelowo.maelowo.entity.InventoryMovementType;
import com.maelowo.maelowo.repository.InventoryMovementRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryMovementRepository movementRepository;

    public ProductService(ProductRepository productRepository, InventoryMovementRepository movementRepository) {
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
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

    @Transactional(readOnly = true)
    public Optional<Product> getActiveProductById(Long id) {
        return productRepository.findByIdAndActiveTrue(id);
    }

    @Transactional(readOnly = true)
    public Page<Product> searchCatalogProducts(
            String search,
            Long categoryId,
            BigDecimal minimumPrice,
            BigDecimal maximumPrice,
            Pageable pageable) {
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        return productRepository.searchActiveCatalogProducts(
                normalizedSearch, categoryId, minimumPrice, maximumPrice, pageable);
    }

    public List<ProductResponse> getActiveProductResponses() {
        return productRepository.findActiveProductResponses();
    }

    public Optional<ProductResponse> getActiveProductResponseById(Long id) {
        return productRepository.findActiveProductResponseById(id);
    }

    public Optional<ProductResponse> getProductResponseById(Long id) {
        return productRepository.findProductResponseById(id);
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
    public Product saveProduct(Product product) {
        if (product.getStockQuantity() == null || product.getStockQuantity() < 0) {
            throw new IllegalArgumentException("Product stock quantity must be zero or greater.");
        }
        boolean isNewProduct = product.getId() == null;
        int openingStock = product.getStockQuantity();
        Product savedProduct = productRepository.saveAndFlush(product);
        if (isNewProduct && openingStock > 0) {
            InventoryMovement movement = new InventoryMovement();
            movement.setProduct(savedProduct);
            movement.setProductName(savedProduct.getName());
            movement.setProductSku(savedProduct.getSku());
            movement.setType(InventoryMovementType.STOCK_IN);
            movement.setQuantityChange(openingStock);
            movement.setStockBefore(0);
            movement.setStockAfter(openingStock);
            movement.setReason("Opening stock entered at product creation.");
            movement.setPerformedBy("System");
            movementRepository.saveAndFlush(movement);
        }
        return savedProduct;
    }

    @Transactional
    public void deleteProduct(Long id) {
        movementRepository.detachProductReferences(id);
        productRepository.deleteById(id);
        productRepository.flush();
    }
}
