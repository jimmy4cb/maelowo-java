package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.entity.Product;
import com.maelowo.maelowo.repository.CategoryRepository;
import com.maelowo.maelowo.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class ShopControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    @Transactional
    void shopSearchesFiltersAndSortsOnlyActiveProducts() throws Exception {
        String unique = UUID.randomUUID().toString();
        Category category = categoryRepository.saveAndFlush(new Category("Shop category " + unique));
        Category otherCategory = categoryRepository.saveAndFlush(new Category("Other category " + unique));
        Product lowerPrice = createProduct("Catalog " + unique + " Alpha", "20.00", true, category);
        Product higherPrice = createProduct("Catalog " + unique + " Beta", "40.00", true, category);
        Product differentCategory = createProduct("Catalog " + unique + " Other", "30.00", true, otherCategory);
        Product inactive = createProduct("Catalog " + unique + " Inactive", "25.00", false, category);

        MvcResult result = mockMvc.perform(get("/shop")
                        .param("q", unique)
                        .param("categoryId", category.getId().toString())
                        .param("minPrice", "20")
                        .param("maxPrice", "40")
                        .param("sort", "price-desc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(higherPrice.getName())))
                .andExpect(content().string(containsString(lowerPrice.getName())))
                .andExpect(content().string(not(containsString(differentCategory.getName()))))
                .andExpect(content().string(not(containsString(inactive.getName()))))
                .andReturn();

        String html = result.getResponse().getContentAsString();
        assertTrue(html.indexOf(higherPrice.getName()) < html.indexOf(lowerPrice.getName()));
    }

    @Test
    @Transactional
    void productDetailsShowStoredInformationAndHideInactiveProducts() throws Exception {
        String unique = UUID.randomUUID().toString();
        Product active = createProduct("Detail product " + unique, "125.50", true, null);
        active.setDescription("Verified catalog description.");
        active = productRepository.saveAndFlush(active);
        Product inactive = createProduct("Hidden detail product " + unique, "100.00", false, null);

        mockMvc.perform(get("/products/{id}", active.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(active.getName())))
                .andExpect(content().string(containsString("Verified catalog description.")))
                .andExpect(content().string(containsString("125.50")))
                .andExpect(content().string(containsString("Ingredient, nutrition, allergen")));

        mockMvc.perform(get("/products/{id}", inactive.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void shopRejectsInvalidPriceRanges() throws Exception {
        mockMvc.perform(get("/shop").param("minPrice", "20").param("maxPrice", "10"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Transactional
    void shopPaginatesMatchingCatalogProducts() throws Exception {
        String unique = UUID.randomUUID().toString();
        Category category = categoryRepository.saveAndFlush(new Category("Paged category " + unique));
        Product firstProduct = null;
        Product lastProduct = null;
        for (int index = 0; index < 13; index++) {
            Product product = createProduct(
                    "Paged " + unique + " " + index, String.valueOf(10 + index), true, category);
            if (index == 0) {
                firstProduct = product;
            } else if (index == 12) {
                lastProduct = product;
            }
        }

        mockMvc.perform(get("/shop")
                        .param("q", unique)
                        .param("categoryId", category.getId().toString())
                        .param("sort", "price-asc")
                        .param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(firstProduct.getName())))
                .andExpect(content().string(not(containsString(lastProduct.getName()))))
                .andExpect(content().string(containsString("Next")));

        mockMvc.perform(get("/shop")
                        .param("q", unique)
                        .param("categoryId", category.getId().toString())
                        .param("sort", "price-asc")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(firstProduct.getName()))))
                .andExpect(content().string(containsString(lastProduct.getName())))
                .andExpect(content().string(containsString("Previous")));
    }

    @Test
    void homeLinksToTheDatabaseBackedShopWithoutTheTemporaryPriceCard() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Browse the full shop")))
                .andExpect(content().string(not(containsString("Image shown is the 800g pack"))));
    }

    private Product createProduct(String name, String price, boolean active, Category category) {
        Product product = new Product();
        product.setName(name);
        product.setSku("SHOP-" + UUID.randomUUID());
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(3);
        product.setActive(active);
        product.setCategory(category);
        return productRepository.saveAndFlush(product);
    }
}
