package com.expensetracker.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 100, message = "Title must be at most 100 characters") String title,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0") BigDecimal amount,

        @NotNull(message = "Expense date is required")
        @PastOrPresent(message = "Expense date cannot be in the future") LocalDate expenseDate,

        @Size(max = 255, message = "Description must be at most 255 characters") String description,

        @NotNull(message = "Category id is required") Long categoryId) {
}
