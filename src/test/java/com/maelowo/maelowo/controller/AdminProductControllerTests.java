package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CategoryRepository;
import com.maelowo.maelowo.repository.InventoryMovementRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class AdminProductControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Test
    void rendersSignInPageWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(containsString("Welcome back")));
    }

    @Test
    void signsInConfiguredAdminAndCreatesAuthenticatedSession() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "test-admin")
                        .param("password", "local-test-password-123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/admin").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("admin"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void deniesNonAdminUsersFromProductManagement() throws Exception {
        mockMvc.perform(get("/admin/products"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersProductList() throws Exception {
        mockMvc.perform(get("/admin/products"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/products/list"))
                .andExpect(content().string(containsString("Manage your product details")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersProductFormWithCategories() throws Exception {
        mockMvc.perform(get("/admin/products/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/products/form"))
                .andExpect(content().string(containsString("Choose a category")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsProductChangesWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/admin/products"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void createsUpdatesAndDeletesProduct() throws Exception {
        Category category = categoryRepository.findAllByOrderByNameAsc().getFirst();
        String sku = "TEST-" + UUID.randomUUID();

        mockMvc.perform(post("/admin/products")
                        .with(csrf())
                        .param("name", "Test harvest pack")
                        .param("sku", sku)
                        .param("categoryId", category.getId().toString())
                        .param("description", "A product created by the admin controller test.")
                        .param("price", "125.50")
                        .param("stockQuantity", "8")
                        .param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"));

        Product saved = productRepository.findBySkuIgnoreCase(sku).orElseThrow();
        assertEquals("Test harvest pack", saved.getName());
        assertEquals(category.getId(), saved.getCategory().getId());
        assertEquals(8, saved.getStockQuantity());
        var openingMovement = inventoryMovementRepository.findAllByProduct_IdOrderByOccurredAtDesc(saved.getId()).getFirst();
        assertEquals(8, openingMovement.getStockAfter());

        mockMvc.perform(post("/admin/products")
                        .with(csrf())
                        .param("id", saved.getId().toString())
                        .param("name", "Updated harvest pack")
                        .param("sku", sku)
                        .param("categoryId", category.getId().toString())
                        .param("description", "Updated by the admin controller test.")
                        .param("price", "130.00")
                        .param("stockQuantity", "6")
                        .param("active", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"));

        assertEquals("Updated harvest pack", productRepository.findById(saved.getId()).orElseThrow().getName());
        assertEquals(8, productRepository.findById(saved.getId()).orElseThrow().getStockQuantity());

        mockMvc.perform(post("/admin/products/{id}/delete", saved.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/products"));

        assertFalse(productRepository.existsById(saved.getId()));
        var preservedMovement = inventoryMovementRepository.findById(openingMovement.getId()).orElseThrow();
        assertNull(preservedMovement.getProduct());
        assertEquals("Test harvest pack", preservedMovement.getProductName());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersCategoryListAndCategoryProducts() throws Exception {
        Category category = categoryRepository.findByNameIgnoreCase("Cereals and Grains").orElseThrow();

        mockMvc.perform(get("/admin/categories"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/categories/list"))
                .andExpect(content().string(containsString("Cereals and Grains")));

        mockMvc.perform(get("/admin/categories/{id}", category.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/categories/detail"))
                .andExpect(content().string(containsString("Products in this category")));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void createsEditsAndDeletesCategory() throws Exception {
        String categoryName = "Test category " + UUID.randomUUID();

        mockMvc.perform(post("/admin/categories")
                        .with(csrf())
                        .param("name", categoryName))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categories"));

        Category category = categoryRepository.findByNameIgnoreCase(categoryName).orElseThrow();
        String updatedName = categoryName + " updated";
        mockMvc.perform(post("/admin/categories")
                        .with(csrf())
                        .param("id", category.getId().toString())
                        .param("name", updatedName))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categories"));

        assertTrue(categoryRepository.findByNameIgnoreCase(updatedName).isPresent());
        mockMvc.perform(post("/admin/categories/{id}/delete", category.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categories"));
        assertFalse(categoryRepository.existsById(category.getId()));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void preventsDeletingCategoryWithAssignedProducts() throws Exception {
        Category category = categoryRepository.findByNameIgnoreCase("Nut Butters").orElseThrow();
        Product product = new Product();
        product.setName("Category deletion guard test");
        product.setSku("TEST-" + UUID.randomUUID());
        product.setCategory(category);
        product.setPrice(new BigDecimal("2.50"));
        product.setStockQuantity(1);
        productRepository.saveAndFlush(product);

        mockMvc.perform(post("/admin/categories/{id}/delete", category.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categories"));

        assertTrue(categoryRepository.existsById(category.getId()));
    }
}
