package com.salesync.inventory.service;

import com.salesync.common.dto.CategoryRequest;
import com.salesync.common.dto.CategoryResponse;
import com.salesync.inventory.domain.Category;
import com.salesync.inventory.repository.CategoryRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final InventoryMapper inventoryMapper;

    public CategoryService(CategoryRepository categoryRepository, InventoryMapper inventoryMapper) {
        this.categoryRepository = categoryRepository;
        this.inventoryMapper = inventoryMapper;
    }

    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAll().stream()
                .map(inventoryMapper::toCategoryResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        categoryRepository.findByNameIgnoreCase(request.name().trim()).ifPresent(category -> {
            throw new IllegalArgumentException("Category already exists");
        });

        Category category = new Category();
        category.setName(request.name().trim());
        category.setDescription(request.description());
        return inventoryMapper.toCategoryResponse(categoryRepository.save(category));
    }

    public Category requireCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new EntityNotFoundException("Category not found"));
    }
}

