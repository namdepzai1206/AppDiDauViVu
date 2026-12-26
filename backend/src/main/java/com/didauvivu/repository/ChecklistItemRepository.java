package com.didauvivu.repository;

import com.didauvivu.entity.ChecklistItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChecklistItemRepository extends JpaRepository<ChecklistItemEntity, Long> {
    List<ChecklistItemEntity> findByTripIdOrderByIdAsc(Long tripId);
}
