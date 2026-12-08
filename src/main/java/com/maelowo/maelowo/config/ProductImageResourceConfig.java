package com.maelowo.maelowo.config;

import com.maelowo.maelowo.service.ProductImageStorage;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ProductImageResourceConfig implements WebMvcConfigurer {

    private final ProductImageStorage productImageStorage;

    public ProductImageResourceConfig(ProductImageStorage productImageStorage) {
        this.productImageStorage = productImageStorage;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/products/**")
                .addResourceLocations(productImageStorage.getResourceLocation());
    }
}
