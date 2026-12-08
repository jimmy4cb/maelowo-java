package com.maelowo.maelowo.config;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.repository.CategoryRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class CategoryDataInitializer implements ApplicationRunner {

    private static final List<String> INITIAL_CATEGORIES = List.of(
            "Cereals and Grains",
            "Flours",
            "Natural Snacks",
            "Nut Butters");

    private final CategoryRepository categoryRepository;

    public CategoryDataInitializer(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String name : INITIAL_CATEGORIES) {
            if (!categoryRepository.existsByNameIgnoreCase(name)) {
                categoryRepository.save(new Category(name));
            }
        }
    }
}
