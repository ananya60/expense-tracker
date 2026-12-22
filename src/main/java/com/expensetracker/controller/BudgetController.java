package com.expensetracker.controller;

import com.expensetracker.dto.BudgetRequest;
import com.expensetracker.dto.BudgetResponse;
import com.expensetracker.service.BudgetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
@Validated
@Tag(name = "Budgets")
public class BudgetController {

    private final BudgetService budgetService;

    @PutMapping
    @Operation(summary = "Set (or change) the budget for a month")
    public BudgetResponse set(@Valid @RequestBody BudgetRequest request) {
        return budgetService.setBudget(request);
    }

    @GetMapping
    public BudgetResponse get(@RequestParam @Min(2000) @Max(2100) int year,
                              @RequestParam @Min(1) @Max(12) int month) {
        return budgetService.getBudget(year, month);
    }
}
