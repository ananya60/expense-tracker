package com.expensetracker.service;

import com.expensetracker.dto.ExpenseRequest;
import com.expensetracker.dto.ExpenseResponse;
import com.expensetracker.entity.Budget;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Expense;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock private ExpenseRepository expenseRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private BudgetRepository budgetRepository;
    @Mock private CurrentUser currentUser;

    @InjectMocks private ExpenseService expenseService;

    private User user;
    private Category category;
    private ExpenseRequest request;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);

        category = new Category();
        category.setId(10L);
        category.setName("Food");
        category.setUser(user);

        request = new ExpenseRequest("Lunch", new BigDecimal("250.00"),
                LocalDate.of(2026, 12, 10), "Office canteen", 10L);
    }

    @Test
    void create_savesExpense_whenCategoryBelongsToUser() {
        when(currentUser.get()).thenReturn(user);
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(category));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        ExpenseResponse response = expenseService.create(request);

        assertEquals("Lunch", response.title());
        assertEquals(new BigDecimal("250.00"), response.amount());
        assertEquals("Food", response.categoryName());
        assertNull(response.budgetWarning());
    }

    @Test
    void create_throwsNotFound_whenCategoryIsNotUsers() {
        when(currentUser.get()).thenReturn(user);
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> expenseService.create(request));
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void create_returnsWarning_whenMonthlyBudgetIsExceeded() {
        Budget budget = new Budget();
        budget.setLimitAmount(new BigDecimal("1000"));

        when(currentUser.get()).thenReturn(user);
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(category));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));
        when(budgetRepository.findByUserIdAndYearAndMonth(1L, 2026, 12)).thenReturn(Optional.of(budget));
        when(expenseRepository.sumByUserAndDateRange(eq(1L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(new BigDecimal("1200"));

        ExpenseResponse response = expenseService.create(request);

        assertNotNull(response.budgetWarning());
        assertTrue(response.budgetWarning().contains("Budget exceeded"));
    }

    @Test
    void delete_throwsNotFound_whenExpenseMissing() {
        when(currentUser.get()).thenReturn(user);
        when(expenseRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> expenseService.delete(99L));
    }
}
