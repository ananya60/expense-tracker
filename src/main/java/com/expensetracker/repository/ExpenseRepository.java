package com.expensetracker.repository;

import com.expensetracker.dto.CategoryTotal;
import com.expensetracker.dto.UserExpenseStats;
import com.expensetracker.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository
        extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    boolean existsByCategoryId(Long categoryId);

    @Query("select sum(e.amount) from Expense e " +
           "where e.user.id = :userId and e.expenseDate between :start and :end")
    BigDecimal sumByUserAndDateRange(@Param("userId") Long userId,
                                     @Param("start") LocalDate start,
                                     @Param("end") LocalDate end);

    @Query("select new com.expensetracker.dto.UserExpenseStats(e.user.id, count(e), sum(e.amount)) " +
           "from Expense e group by e.user.id")
    List<UserExpenseStats> statsPerUser();

    @Query("select new com.expensetracker.dto.CategoryTotal(c.name, sum(e.amount)) " +
           "from Expense e join e.category c " +
           "where e.user.id = :userId and e.expenseDate between :start and :end " +
           "group by c.name order by sum(e.amount) desc")
    List<CategoryTotal> totalsByCategory(@Param("userId") Long userId,
                                         @Param("start") LocalDate start,
                                         @Param("end") LocalDate end);
}
