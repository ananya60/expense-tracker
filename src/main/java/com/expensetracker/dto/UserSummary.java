package com.expensetracker.dto;

import java.math.BigDecimal;

public record UserSummary(Long id, String name, String email, String role,
                          long expenseCount, BigDecimal totalSpent) {
}
