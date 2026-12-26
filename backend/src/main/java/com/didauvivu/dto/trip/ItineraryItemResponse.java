package com.didauvivu.dto.trip;

import com.didauvivu.entity.ItineraryItemEntity;

import java.math.BigDecimal;
import java.time.Instant;

public record ItineraryItemResponse(
        Long id,
        Long tripId,
        Integer dayNumber,
        String timeSlot,
        String placeName,
        String description,
        String address,
        Double latitude,
        Double longitude,
        BigDecimal estimatedCost,
        Integer sortOrder,
        Instant updatedAt
) {
    public static ItineraryItemResponse from(ItineraryItemEntity e) {
        return new ItineraryItemResponse(
                e.getId(), e.getTripId(), e.getDayNumber(), e.getTimeSlot(),
                e.getPlaceName(), e.getDescription(), e.getAddress(),
                e.getLatitude(), e.getLongitude(), e.getEstimatedCost(),
                e.getSortOrder(), e.getUpdatedAt()
        );
    }
}
