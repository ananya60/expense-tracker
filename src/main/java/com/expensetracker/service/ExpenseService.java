package com.expensetracker.service;

import com.expensetracker.dto.ExpenseRequest;
import com.expensetracker.dto.ExpenseResponse;
import com.expensetracker.dto.PageResponse;
import com.expensetracker.entity.Budget;
import com.expensetracker.entity.Category;
import com.expensetracker.entity.Expense;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.CategoryRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.ExpenseSpecifications;
import com.expensetracker.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("expenseDate", "amount", "title", "id");
    private static final int MAX_PAGE_SIZE = 50;

    private final ExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;
    private final BudgetRepository budgetRepository;
    private final CurrentUser currentUser;

    @Transactional
    public ExpenseResponse create(ExpenseRequest request) {
        User user = currentUser.get();
        Category category = findCategory(request.categoryId(), user.getId());

        Expense expense = new Expense();
        expense.setUser(user);
        apply(expense, request, category);

        Expense saved = expenseRepository.save(expense);
        return toResponse(saved, budgetWarning(user.getId(), saved.getExpenseDate()));
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getById(Long id) {
        return toResponse(findExpense(id, currentUser.get().getId()), null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ExpenseResponse> search(Long categoryId, LocalDate from, LocalDate to,
                                                String keyword, int page, int size,
                                                String sortBy, String direction) {
        User user = currentUser.get();

        Specification<Expense> spec = Specification
                .where(ExpenseSpecifications.belongsTo(user.getId()))
                .and(ExpenseSpecifications.hasCategory(categoryId))
                .and(ExpenseSpecifications.dateFrom(from))
                .and(ExpenseSpecifications.dateTo(to))
                .and(ExpenseSpecifications.titleContains(keyword));

        String sortField = SORTABLE_FIELDS.contains(sortBy) ? sortBy : "expenseDate";
        Sort sort = "asc".equalsIgnoreCase(direction)
                ? Sort.by(sortField).ascending()
                : Sort.by(sortField).descending();
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);

        Page<ExpenseResponse> result = expenseRepository.findAll(spec, pageable)
                .map(e -> toResponse(e, null));
        return PageResponse.from(result);
    }

    @Transactional
    public ExpenseResponse update(Long id, ExpenseRequest request) {
        User user = currentUser.get();
        Expense expense = findExpense(id, user.getId());
        Category category = findCategory(request.categoryId(), user.getId());

        apply(expense, request, category);
        Expense saved = expenseRepository.save(expense);
        return toResponse(saved, budgetWarning(user.getId(), saved.getExpenseDate()));
    }

    @Transactional
    public void delete(Long id) {
        expenseRepository.delete(findExpense(id, currentUser.get().getId()));
    }

    // ---------- helpers ----------

    private void apply(Expense e, ExpenseRequest r, Category category) {
        e.setTitle(r.title().trim());
        e.setAmount(r.amount());
        e.setExpenseDate(r.expenseDate());
        e.setDescription(r.description());
        e.setCategory(category);
    }

    private Category findCategory(Long categoryId, Long userId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id " + categoryId));
    }

    private Expense findExpense(Long id, Long userId) {
        return expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found with id " + id));
    }

    /** Business rule: warn when this month's total goes above the budget. */
    private String budgetWarning(Long userId, LocalDate date) {
        Budget budget = budgetRepository
                .findByUserIdAndYearAndMonth(userId, date.getYear(), date.getMonthValue())
                .orElse(null);
        if (budget == null) return null;

        YearMonth ym = YearMonth.from(date);
        BigDecimal spent = expenseRepository.sumByUserAndDateRange(userId, ym.atDay(1), ym.atEndOfMonth());
        if (spent == null) spent = BigDecimal.ZERO;

        if (spent.compareTo(budget.getLimitAmount()) > 0) {
            return "Budget exceeded: spent " + spent + " of " + budget.getLimitAmount()
                    + " for " + ym;
        }
        return null;
    }

    private ExpenseResponse toResponse(Expense e, String warning) {
        return new ExpenseResponse(e.getId(), e.getTitle(), e.getAmount(), e.getExpenseDate(),
                e.getDescription(), e.getCategory().getId(), e.getCategory().getName(), warning);
    }
}
