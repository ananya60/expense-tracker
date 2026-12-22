package com.expensetracker.service;

import com.expensetracker.dto.UserExpenseStats;
import com.expensetracker.dto.UserSummary;
import com.expensetracker.repository.ExpenseRepository;
import com.expensetracker.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;

    @Transactional(readOnly = true)
    public List<UserSummary> getAllUsers() {
        Map<Long, UserExpenseStats> stats = expenseRepository.statsPerUser().stream()
                .collect(Collectors.toMap(UserExpenseStats::userId, Function.identity()));

        return userRepository.findAll().stream().map(u -> {
            UserExpenseStats s = stats.get(u.getId());
            long count = s == null ? 0 : s.expenseCount();
            BigDecimal total = s == null || s.totalSpent() == null ? BigDecimal.ZERO : s.totalSpent();
            return new UserSummary(u.getId(), u.getName(), u.getEmail(), u.getRole().name(), count, total);
        }).toList();
    }
}
