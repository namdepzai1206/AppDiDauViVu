package com.didauvivu.controller;

import com.didauvivu.dto.budget.ExpenseDtos;
import com.didauvivu.service.BudgetChecklistService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trips/{tripId}/expenses")
public class BudgetController {

    private final BudgetChecklistService service;

    public BudgetController(BudgetChecklistService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ExpenseDtos.BudgetSummaryResponse> summary(
            Authentication authentication,
            @PathVariable Long tripId) {
        return ResponseEntity.ok(service.getBudgetSummary(authentication.getName(), tripId));
    }

    @PostMapping
    public ResponseEntity<ExpenseDtos.ExpenseResponse> addExpense(
            Authentication authentication,
            @PathVariable Long tripId,
            @Valid @RequestBody ExpenseDtos.CreateExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addExpense(authentication.getName(), tripId, request));
    }

    @DeleteMapping("/{expenseId}")
    public ResponseEntity<Void> deleteExpense(
            Authentication authentication,
            @PathVariable Long tripId,
            @PathVariable Long expenseId) {
        service.deleteExpense(authentication.getName(), tripId, expenseId);
        return ResponseEntity.noContent().build();
    }
}
