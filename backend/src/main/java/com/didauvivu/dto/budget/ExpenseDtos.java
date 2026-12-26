package com.didauvivu.dto.budget;

import com.didauvivu.entity.ExpenseEntity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ExpenseDtos {

    private ExpenseDtos() {}

    public record CreateExpenseRequest(
            @NotBlank @Size(max = 200) String title,
            @NotNull @DecimalMin("0") BigDecimal amount,
            @NotBlank @Pattern(regexp = "FOOD|TRANSPORT|STAY|TICKET|OTHER") String category,
            LocalDate spentAt
    ) {}

    public record ExpenseResponse(
            Long id,
            Long tripId,
            Long paidByUserId,
            String title,
            BigDecimal amount,
            String category,
            LocalDate spentAt
    ) {
        public static ExpenseResponse from(ExpenseEntity e) {
            return new ExpenseResponse(
                    e.getId(), e.getTripId(), e.getPaidByUserId(),
                    e.getTitle(), e.getAmount(), e.getCategory(), e.getSpentAt()
            );
        }
    }

    public record BudgetSummaryResponse(
            BigDecimal totalBudget,
            BigDecimal totalSpent,
            boolean overBudget,
            List<ExpenseResponse> expenses
    ) {}
}
