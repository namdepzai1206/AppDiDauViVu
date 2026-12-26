package com.didauvivu.dto.trip;

import java.time.Instant;

public record TripEventDto(
        String eventType,
        Long tripId,
        Instant timestamp
) {
    public static TripEventDto of(String eventType, Long tripId) {
        return new TripEventDto(eventType, tripId, Instant.now());
    }
}
