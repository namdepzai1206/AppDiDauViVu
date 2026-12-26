package com.didauvivu.service;

import com.didauvivu.dto.budget.ExpenseDtos;
import com.didauvivu.dto.checklist.ChecklistDtos;
import com.didauvivu.entity.ChecklistItemEntity;
import com.didauvivu.entity.ExpenseEntity;
import com.didauvivu.entity.TripEntity;
import com.didauvivu.entity.UserEntity;
import com.didauvivu.repository.ChecklistItemRepository;
import com.didauvivu.repository.ExpenseRepository;
import com.didauvivu.repository.TripRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class BudgetChecklistService {

    private final ExpenseRepository expenseRepository;
    private final ChecklistItemRepository checklistRepository;
    private final TripRepository tripRepository;
    private final TripService tripService;
    private final AuthService authService;

    public BudgetChecklistService(
            ExpenseRepository expenseRepository,
            ChecklistItemRepository checklistRepository,
            TripRepository tripRepository,
            TripService tripService,
            AuthService authService) {
        this.expenseRepository = expenseRepository;
        this.checklistRepository = checklistRepository;
        this.tripRepository = tripRepository;
        this.tripService = tripService;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public ExpenseDtos.BudgetSummaryResponse getBudgetSummary(String email, Long tripId) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());
        TripEntity trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new EntityNotFoundException("Trip not found"));

        List<ExpenseDtos.ExpenseResponse> expenses = expenseRepository.findByTripIdOrderBySpentAtDescIdDesc(tripId)
                .stream()
                .map(ExpenseDtos.ExpenseResponse::from)
                .toList();

        BigDecimal totalSpent = expenses.stream()
                .map(ExpenseDtos.ExpenseResponse::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean overBudget = trip.getTotalBudget().compareTo(BigDecimal.ZERO) > 0
                && totalSpent.compareTo(trip.getTotalBudget()) > 0;

        return new ExpenseDtos.BudgetSummaryResponse(trip.getTotalBudget(), totalSpent, overBudget, expenses);
    }

    @Transactional
    public ExpenseDtos.ExpenseResponse addExpense(String email, Long tripId, ExpenseDtos.CreateExpenseRequest req) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());

        ExpenseEntity entity = new ExpenseEntity();
        entity.setTripId(tripId);
        entity.setPaidByUserId(user.getId());
        entity.setTitle(req.title().trim());
        entity.setAmount(req.amount());
        entity.setCategory(req.category());
        entity.setSpentAt(req.spentAt() != null ? req.spentAt() : LocalDate.now());

        ExpenseDtos.ExpenseResponse saved = ExpenseDtos.ExpenseResponse.from(expenseRepository.save(entity));
        tripService.broadcastTripEvent(tripId, "EXPENSE_UPDATED");
        return saved;
    }

    @Transactional
    public void deleteExpense(String email, Long tripId, Long expenseId) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());

        ExpenseEntity entity = expenseRepository.findById(expenseId)
                .filter(e -> e.getTripId().equals(tripId))
                .orElseThrow(() -> new EntityNotFoundException("Expense not found"));

        expenseRepository.delete(entity);
        tripService.broadcastTripEvent(tripId, "EXPENSE_UPDATED");
    }

    @Transactional(readOnly = true)
    public List<ChecklistDtos.ChecklistItemResponse> listChecklist(String email, Long tripId) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());
        return checklistRepository.findByTripIdOrderByIdAsc(tripId).stream()
                .map(ChecklistDtos.ChecklistItemResponse::from)
                .toList();
    }

    @Transactional
    public ChecklistDtos.ChecklistItemResponse addChecklistItem(
            String email, Long tripId, ChecklistDtos.CreateChecklistRequest req) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());

        ChecklistItemEntity entity = new ChecklistItemEntity();
        entity.setTripId(tripId);
        entity.setItemName(req.itemName().trim());
        entity.setChecked(false);
        entity.setCreatedBy(user.getId());

        ChecklistDtos.ChecklistItemResponse saved = ChecklistDtos.ChecklistItemResponse.from(checklistRepository.save(entity));
        tripService.broadcastTripEvent(tripId, "CHECKLIST_UPDATED");
        return saved;
    }

    @Transactional
    public ChecklistDtos.ChecklistItemResponse toggleChecklistItem(String email, Long tripId, Long itemId) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());

        ChecklistItemEntity entity = checklistRepository.findById(itemId)
                .filter(c -> c.getTripId().equals(tripId))
                .orElseThrow(() -> new EntityNotFoundException("Checklist item not found"));

        entity.setChecked(!entity.isChecked());
        ChecklistDtos.ChecklistItemResponse saved = ChecklistDtos.ChecklistItemResponse.from(checklistRepository.save(entity));
        tripService.broadcastTripEvent(tripId, "CHECKLIST_UPDATED");
        return saved;
    }

    @Transactional
    public void deleteChecklistItem(String email, Long tripId, Long itemId) {
        UserEntity user = authService.getByEmail(email);
        tripService.requireMember(tripId, user.getId());

        ChecklistItemEntity entity = checklistRepository.findById(itemId)
                .filter(c -> c.getTripId().equals(tripId))
                .orElseThrow(() -> new EntityNotFoundException("Checklist item not found"));

        checklistRepository.delete(entity);
        tripService.broadcastTripEvent(tripId, "CHECKLIST_UPDATED");
    }
}
