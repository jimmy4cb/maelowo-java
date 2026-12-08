package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CategoryRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class ProductControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    @Transactional
    void publicApiReturnsActiveProductFieldsWithoutInternalStockOrStatus() throws Exception {
        Product product = createProduct("Public API product " + UUID.randomUUID(), true, 12);
        Category category = categoryRepository.saveAndFlush(
                new Category("Public API category " + UUID.randomUUID()));
        product.setCategory(category);
        product = productRepository.saveAndFlush(product);

        mockMvc.perform(get("/api/products/{id}", product.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(product.getName()))
                .andExpect(jsonPath("$.categoryName").value(category.getName()))
                .andExpect(jsonPath("$.inStock").value(true))
                .andExpect(jsonPath("$.stockQuantity").doesNotExist())
                .andExpect(jsonPath("$.active").doesNotExist());
    }

    @Test
    @Transactional
    void publicApiDoesNotExposeInactiveProductsById() throws Exception {
        Product product = createProduct("Inactive API product " + UUID.randomUUID(), false, 4);

        mockMvc.perform(get("/api/products/{id}", product.getId()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(product.getName()))));
    }

    @Test
    void productWriteApiRequiresAdministratorAuthentication() throws Exception {
        mockMvc.perform(post("/api/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Unauthorized API product",
                                  "price": 25.00,
                                  "stockQuantity": 1,
                                  "active": true
                                }
                                """))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void validatesProductApiCreateRequests() throws Exception {
        mockMvc.perform(post("/api/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " ",
                                  "price": 0,
                                  "stockQuantity": -1,
                                  "active": true
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void administratorProductWriteApiReturnsLimitedResponseDto() throws Exception {
        String unique = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/products")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Admin API product %s",
                                  "price": 25.00,
                                  "stockQuantity": 3,
                                  "active": true
                                }
                                """.formatted(unique)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Admin API product " + unique))
                .andExpect(jsonPath("$.inStock").value(true))
                .andExpect(jsonPath("$.stockQuantity").doesNotExist())
                .andExpect(jsonPath("$.active").doesNotExist());
    }

    private Product createProduct(String name, boolean active, int stockQuantity) {
        Product product = new Product();
        product.setName(name);
        product.setSku("API-" + UUID.randomUUID());
        product.setPrice(new BigDecimal("125.00"));
        product.setStockQuantity(stockQuantity);
        product.setActive(active);
        return productRepository.saveAndFlush(product);
    }
}
