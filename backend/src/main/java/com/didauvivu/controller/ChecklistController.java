package com.didauvivu.controller;

import com.didauvivu.dto.checklist.ChecklistDtos;
import com.didauvivu.service.BudgetChecklistService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{tripId}/checklist")
public class ChecklistController {

    private final BudgetChecklistService service;

    public ChecklistController(BudgetChecklistService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ChecklistDtos.ChecklistItemResponse>> list(
            Authentication authentication,
            @PathVariable Long tripId) {
        return ResponseEntity.ok(service.listChecklist(authentication.getName(), tripId));
    }

    @PostMapping
    public ResponseEntity<ChecklistDtos.ChecklistItemResponse> add(
            Authentication authentication,
            @PathVariable Long tripId,
            @Valid @RequestBody ChecklistDtos.CreateChecklistRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addChecklistItem(authentication.getName(), tripId, request));
    }

    @PatchMapping("/{itemId}/toggle")
    public ResponseEntity<ChecklistDtos.ChecklistItemResponse> toggle(
            Authentication authentication,
            @PathVariable Long tripId,
            @PathVariable Long itemId) {
        return ResponseEntity.ok(service.toggleChecklistItem(authentication.getName(), tripId, itemId));
    }

    @DeleteMapping("/{itemId}")
    public ResponseEntity<Void> delete(
            Authentication authentication,
            @PathVariable Long tripId,
            @PathVariable Long itemId) {
        service.deleteChecklistItem(authentication.getName(), tripId, itemId);
        return ResponseEntity.noContent().build();
    }
}
