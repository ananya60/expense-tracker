package com.expensetracker.service;

import com.expensetracker.dto.CategoryRequest;
import com.expensetracker.dto.CategoryResponse;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.User;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.DuplicateResourceException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ExpenseRepository expenseRepository;
    private final CurrentUser currentUser;

    @Transactional(readOnly = true)
    public List<CategoryResponse> getAll() {
        return categoryRepository.findByUserIdOrderByNameAsc(currentUser.get().getId())
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        User user = currentUser.get();
        String name = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCase(user.getId(), name)) {
            throw new DuplicateResourceException("Category '" + name + "' already exists");
        }
        Category c = new Category();
        c.setName(name);
        c.setUser(user);
        return toResponse(categoryRepository.save(c));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        User user = currentUser.get();
        Category c = find(id, user.getId());
        String name = request.name().trim();
        if (!c.getName().equalsIgnoreCase(name)
                && categoryRepository.existsByUserIdAndNameIgnoreCase(user.getId(), name)) {
            throw new DuplicateResourceException("Category '" + name + "' already exists");
        }
        c.setName(name);
        return toResponse(categoryRepository.save(c));
    }

    @Transactional
    public void delete(Long id) {
        Category c = find(id, currentUser.get().getId());
        if (expenseRepository.existsByCategoryId(id)) {
            throw new BadRequestException("Cannot delete a category that still has expenses");
        }
        categoryRepository.delete(c);
    }

    private Category find(Long id, Long userId) {
        return categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id " + id));
    }

    private CategoryResponse toResponse(Category c) {
        return new CategoryResponse(c.getId(), c.getName());
    }
}
