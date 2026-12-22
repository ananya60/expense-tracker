package com.expensetracker.service;

import com.expensetracker.dto.BudgetRequest;
import com.expensetracker.dto.BudgetResponse;
import com.expensetracker.entity.Budget;
import com.expensetracker.entity.User;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CurrentUser currentUser;

    /** Creates the budget for that month, or updates it if one already exists (upsert). */
    @Transactional
    public BudgetResponse setBudget(BudgetRequest request) {
        User user = currentUser.get();
        Budget budget = budgetRepository
                .findByUserIdAndYearAndMonth(user.getId(), request.year(), request.month())
                .orElseGet(() -> {
                    Budget b = new Budget();
                    b.setUser(user);
                    b.setYear(request.year());
                    b.setMonth(request.month());
                    return b;
                });
        budget.setLimitAmount(request.limitAmount());
        return toResponse(budgetRepository.save(budget));
    }

    @Transactional(readOnly = true)
    public BudgetResponse getBudget(int year, int month) {
        Budget budget = budgetRepository
                .findByUserIdAndYearAndMonth(currentUser.get().getId(), year, month)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No budget set for " + year + "-" + String.format("%02d", month)));
        return toResponse(budget);
    }

    private BudgetResponse toResponse(Budget b) {
        return new BudgetResponse(b.getId(), b.getYear(), b.getMonth(), b.getLimitAmount());
    }
}
