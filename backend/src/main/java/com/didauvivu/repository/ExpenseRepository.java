package com.didauvivu.repository;

import com.didauvivu.entity.ExpenseEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExpenseRepository extends JpaRepository<ExpenseEntity, Long> {
    List<ExpenseEntity> findByTripIdOrderBySpentAtDescIdDesc(Long tripId);
}
