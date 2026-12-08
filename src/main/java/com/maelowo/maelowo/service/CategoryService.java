package com.maelowo.maelowo.service;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CategoryRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import com.maelowo.maelowo.dto.CategorySummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAllByOrderByNameAsc();
    }

    public List<CategorySummary> getCategorySummaries() {
        return categoryRepository.findCategorySummaries();
    }

    public Optional<Category> getCategoryById(Long id) {
        return categoryRepository.findById(id);
    }

    public List<Product> getProductsByCategory(Long categoryId) {
        return productRepository.findAllByCategory_IdOrderByNameAsc(categoryId);
    }

    public boolean isNameInUse(String name, Long categoryId) {
        if (name == null || name.isBlank()) {
            return false;
        }
        return categoryId == null
                ? categoryRepository.existsByNameIgnoreCase(name.trim())
                : categoryRepository.existsByNameIgnoreCaseAndIdNot(name.trim(), categoryId);
    }

    public boolean hasProducts(Long categoryId) {
        return productRepository.existsByCategory_Id(categoryId);
    }

    @Transactional
    public Category saveCategory(Category category) {
        return categoryRepository.saveAndFlush(category);
    }

    @Transactional
    public boolean deleteCategoryIfUnused(Long categoryId) {
        if (productRepository.existsByCategory_Id(categoryId)) {
            return false;
        }
        categoryRepository.deleteById(categoryId);
        categoryRepository.flush();
        return true;
    }
}
