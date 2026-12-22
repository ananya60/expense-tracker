package com.expensetracker.dto;

import java.math.BigDecimal;

public record UserExpenseStats(Long userId, Long expenseCount, BigDecimal totalSpent) {
}
