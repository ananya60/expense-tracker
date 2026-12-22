package com.expensetracker.dto;

import java.math.BigDecimal;

public record BudgetResponse(Long id, int year, int month, BigDecimal limitAmount) {
}
