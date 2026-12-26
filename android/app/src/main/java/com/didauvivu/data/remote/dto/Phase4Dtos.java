package com.didauvivu.data.remote.dto;

import java.math.BigDecimal;
import java.util.List;

public final class Phase4Dtos {

    private Phase4Dtos() {}

    public static class WeatherResponse {
        public String city;
        public double temperatureCelsius;
        public String description;
        public int humidity;
        public double windSpeed;
    }

    public static class CreateExpenseRequest {
        public final String title;
        public final BigDecimal amount;
        public final String category;
        public final String spentAt;

        public CreateExpenseRequest(String title, BigDecimal amount, String category, String spentAt) {
            this.title = title;
            this.amount = amount;
            this.category = category;
            this.spentAt = spentAt;
        }
    }

    public static class ExpenseResponse {
        public Long id;
        public Long tripId;
        public Long paidByUserId;
        public String title;
        public BigDecimal amount;
        public String category;
        public String spentAt;
    }

    public static class BudgetSummaryResponse {
        public BigDecimal totalBudget;
        public BigDecimal totalSpent;
        public boolean overBudget;
        public List<ExpenseResponse> expenses;
    }

    public static class CreateChecklistRequest {
        public final String itemName;

        public CreateChecklistRequest(String itemName) {
            this.itemName = itemName;
        }
    }

    public static class ChecklistItemResponse {
        public Long id;
        public Long tripId;
        public String itemName;
        public boolean checked;
    }
}
