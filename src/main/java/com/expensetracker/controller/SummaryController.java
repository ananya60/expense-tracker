package com.expensetracker.controller;

import com.expensetracker.dto.MonthlySummaryResponse;
import com.expensetracker.service.SummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/summary")
@RequiredArgsConstructor
@Validated
@Tag(name = "Summary")
public class SummaryController {

    private final SummaryService summaryService;

    @GetMapping("/monthly")
    @Operation(summary = "Total spent, budget status and per-category totals for a month")
    public MonthlySummaryResponse monthly(@RequestParam @Min(2000) @Max(2100) int year,
                                          @RequestParam @Min(1) @Max(12) int month) {
        return summaryService.monthly(year, month);
    }
}
