package com.didauvivu.dto.trip;

import com.didauvivu.entity.TripEntity;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TripSummaryResponse(
        Long id,
        String title,
        String destination,
        Double latitude,
        Double longitude,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalBudget,
        String inviteCode,
        Long ownerId
) {
    public static TripSummaryResponse from(TripEntity t) {
        return new TripSummaryResponse(
                t.getId(), t.getTitle(), t.getDestination(),
                t.getLatitude(), t.getLongitude(), t.getStartDate(),
                t.getEndDate(), t.getTotalBudget(), t.getInviteCode(), t.getOwnerId()
        );
    }
}
