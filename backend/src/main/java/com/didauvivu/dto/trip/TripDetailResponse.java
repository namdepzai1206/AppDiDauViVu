package com.didauvivu.dto.trip;

import com.didauvivu.entity.TripEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TripDetailResponse(
        Long id,
        String title,
        String destination,
        Double latitude,
        Double longitude,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalBudget,
        String inviteCode,
        Long ownerId,
        String myRole,
        List<ItineraryItemResponse> itinerary
) {
    public static TripDetailResponse of(TripEntity t, String myRole, List<ItineraryItemResponse> itinerary) {
        return new TripDetailResponse(
                t.getId(), t.getTitle(), t.getDestination(),
                t.getLatitude(), t.getLongitude(), t.getStartDate(),
                t.getEndDate(), t.getTotalBudget(), t.getInviteCode(),
                t.getOwnerId(), myRole, itinerary
        );
    }
}
