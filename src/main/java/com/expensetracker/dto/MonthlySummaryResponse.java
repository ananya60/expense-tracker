package com.expensetracker.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MonthlySummaryResponse(
        int year,
        int month,
        BigDecimal totalSpent,
        BigDecimal budget,
        BigDecimal remaining,
        boolean overBudget,
        List<CategoryTotal> byCategory) {
}
