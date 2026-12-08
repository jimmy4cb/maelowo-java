package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.InventoryMovementType;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.InventoryMovementRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import com.maelowo.maelowo.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class AdminInventoryControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryMovementRepository movementRepository;

    @Test
    void requiresAdminAuthenticationForInventoryPages() throws Exception {
        mockMvc.perform(get("/admin/inventory"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void recordsStockInStockOutAndCountedAdjustments() throws Exception {
        Product product = createProduct("Inventory test " + UUID.randomUUID(), 10);
        Product lowStockProduct = createProduct("Low stock test " + UUID.randomUUID(), 5);

        mockMvc.perform(get("/admin/inventory"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/inventory/list"))
                .andExpect(content().string(containsString(product.getName())))
                .andExpect(content().string(containsString(lowStockProduct.getName())))
                .andExpect(content().string(containsString("Low stock")));

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("lowStockProducts",
                        hasItem(hasProperty("id", is(lowStockProduct.getId())))));

        mockMvc.perform(get("/admin/inventory/{id}/adjust", product.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/inventory/adjust"))
                .andExpect(content().string(containsString(product.getName())));

        mockMvc.perform(post("/admin/inventory/{id}/adjust", product.getId())
                        .with(csrf())
                        .param("type", "STOCK_IN")
                        .param("quantity", "5")
                        .param("reason", "Supplier delivery"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/inventory"));

        mockMvc.perform(post("/admin/inventory/{id}/adjust", product.getId())
                        .with(csrf())
                        .param("type", "STOCK_OUT")
                        .param("quantity", "2")
                        .param("reason", "Damaged stock"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/admin/inventory/{id}/adjust", product.getId())
                        .with(csrf())
                        .param("type", "SET_STOCK")
                        .param("quantity", "0")
                        .param("reason", "Cycle count"))
                .andExpect(status().is3xxRedirection());

        assertEquals(0, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
        var movements = movementRepository.findAllByProduct_IdOrderByOccurredAtDesc(product.getId());
        assertEquals(4, movements.size());
        assertTrue(movements.stream().anyMatch(movement ->
                movement.getType() == InventoryMovementType.STOCK_IN
                        && movement.getQuantityChange() == 5
                        && movement.getReason().equals("Supplier delivery")));
        assertTrue(movements.stream().anyMatch(movement ->
                movement.getType() == InventoryMovementType.STOCK_OUT
                        && movement.getQuantityChange() == -2
                        && movement.getReason().equals("Damaged stock")));
        assertTrue(movements.stream().anyMatch(movement ->
                movement.getType() == InventoryMovementType.ADJUSTMENT
                        && movement.getStockBefore() == 13
                        && movement.getStockAfter() == 0));
        assertTrue(movements.stream().anyMatch(movement ->
                movement.getReason().equals("Opening stock entered at product creation.")));
    }

    @Test
    @Transactional
    @WithMockUser(roles = "ADMIN")
    void rejectsStockOutAboveAvailableQuantityWithoutChangingStock() throws Exception {
        Product product = createProduct("Insufficient stock test " + UUID.randomUUID(), 0);

        mockMvc.perform(post("/admin/inventory/{id}/adjust", product.getId())
                        .with(csrf())
                        .param("type", "STOCK_OUT")
                        .param("quantity", "1")
                        .param("reason", "Invalid stock-out"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/inventory/adjust"))
                .andExpect(content().string(containsString("Only 0 units are available.")));

        assertEquals(0, productRepository.findById(product.getId()).orElseThrow().getStockQuantity());
        assertTrue(movementRepository.findAllByProduct_IdOrderByOccurredAtDesc(product.getId()).isEmpty());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rejectsStockChangesWithoutCsrfToken() throws Exception {
        mockMvc.perform(post("/admin/inventory/1/adjust")
                        .param("type", "STOCK_IN")
                        .param("quantity", "1")
                        .param("reason", "Test"))
                .andExpect(status().isForbidden());
    }

    private Product createProduct(String name, int quantity) {
        Product product = new Product();
        product.setName(name);
        product.setSku("INV-" + UUID.randomUUID());
        product.setPrice(new BigDecimal("100.00"));
        product.setStockQuantity(quantity);
        return productService.saveProduct(product);
    }
}
