package com.didauvivu.repository;

import com.didauvivu.entity.ItineraryItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ItineraryItemRepository extends JpaRepository<ItineraryItemEntity, Long> {
    List<ItineraryItemEntity> findByTripIdOrderByDayNumberAscSortOrderAsc(Long tripId);
}
