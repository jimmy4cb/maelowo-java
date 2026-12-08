package com.maelowo.maelowo.controller;

import com.maelowo.maelowo.entity.Category;
import com.maelowo.maelowo.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/categories")
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public String listCategories(Model model) {
        model.addAttribute("categories", categoryService.getCategorySummaries());
        return "admin/categories/list";
    }

    @GetMapping("/new")
    public String newCategory(Model model) {
        prepareForm(model, new CategoryForm(), "Add category");
        return "admin/categories/form";
    }

    @GetMapping("/{id}")
    public String viewCategory(@PathVariable Long id, Model model) {
        Category category = findCategory(id);
        model.addAttribute("category", category);
        model.addAttribute("products", categoryService.getProductsByCategory(id));
        return "admin/categories/detail";
    }

    @GetMapping("/{id}/edit")
    public String editCategory(@PathVariable Long id, Model model) {
        Category category = findCategory(id);
        CategoryForm form = new CategoryForm();
        form.setId(category.getId());
        form.setName(category.getName());
        prepareForm(model, form, "Edit category");
        return "admin/categories/form";
    }

    @PostMapping
    public String saveCategory(
            @Valid @ModelAttribute("categoryForm") CategoryForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        Category existing = form.getId() == null ? null : findCategory(form.getId());
        if (categoryService.isNameInUse(form.getName(), form.getId())) {
            bindingResult.rejectValue("name", "category.name.duplicate", "A category with this name already exists.");
        }

        if (bindingResult.hasErrors()) {
            prepareForm(model, form, form.getId() == null ? "Add category" : "Edit category");
            return "admin/categories/form";
        }

        Category category = existing == null ? new Category() : existing;
        category.setName(form.getName().trim());
        try {
            categoryService.saveCategory(category);
        } catch (DataIntegrityViolationException ex) {
            bindingResult.rejectValue("name", "category.name.conflict", "A category with this name already exists.");
            prepareForm(model, form, form.getId() == null ? "Add category" : "Edit category");
            return "admin/categories/form";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Category saved.");
        return "redirect:/admin/categories";
    }

    @PostMapping("/{id}/delete")
    public String deleteCategory(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        findCategory(id);
        try {
            if (!categoryService.deleteCategoryIfUnused(id)) {
                redirectAttributes.addFlashAttribute(
                        "warningMessage", "This category still has products. Reassign them before deleting it.");
                return "redirect:/admin/categories";
            }
        } catch (DataIntegrityViolationException ex) {
            redirectAttributes.addFlashAttribute(
                    "warningMessage", "This category still has products and could not be deleted.");
            return "redirect:/admin/categories";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Category deleted.");
        return "redirect:/admin/categories";
    }

    private Category findCategory(Long id) {
        return categoryService.getCategoryById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
    }

    private void prepareForm(Model model, CategoryForm form, String title) {
        model.addAttribute("categoryForm", form);
        model.addAttribute("formTitle", title);
    }
}
