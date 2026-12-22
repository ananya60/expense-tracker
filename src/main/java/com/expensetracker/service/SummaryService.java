package com.expensetracker.service;

import com.expensetracker.dto.CategoryTotal;
import com.expensetracker.dto.MonthlySummaryResponse;
import com.expensetracker.entity.User;
import com.expensetracker.repository.BudgetRepository;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SummaryService {

    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final CurrentUser currentUser;

    @Transactional(readOnly = true)
    public MonthlySummaryResponse monthly(int year, int month) {
        User user = currentUser.get();
        YearMonth ym = YearMonth.of(year, month);

        BigDecimal spent = expenseRepository.sumByUserAndDateRange(user.getId(), ym.atDay(1), ym.atEndOfMonth());
        if (spent == null) spent = BigDecimal.ZERO;

        List<CategoryTotal> byCategory =
                expenseRepository.totalsByCategory(user.getId(), ym.atDay(1), ym.atEndOfMonth());

        BigDecimal limit = budgetRepository.findByUserIdAndYearAndMonth(user.getId(), year, month)
                .map(b -> b.getLimitAmount())
                .orElse(null);

        BigDecimal remaining = limit == null ? null : limit.subtract(spent);
        boolean over = limit != null && spent.compareTo(limit) > 0;

        return new MonthlySummaryResponse(year, month, spent, limit, remaining, over, byCategory);
    }
}
