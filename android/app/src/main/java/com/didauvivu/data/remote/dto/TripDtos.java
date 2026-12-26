package com.didauvivu.data.remote.dto;

import java.math.BigDecimal;

public final class TripDtos {

    private TripDtos() {}

    public static class TripSummaryResponse {
        public Long id;
        public String title;
        public String destination;
        public Double latitude;
        public Double longitude;
        public String startDate;
        public String endDate;
        public BigDecimal totalBudget;
        public String inviteCode;
        public Long ownerId;
    }

    public static class JoinTripRequest {
        public final String inviteCode;

        public JoinTripRequest(String inviteCode) {
            this.inviteCode = inviteCode;
        }
    }

    public static class CreateItineraryItemRequest {
        public final Integer dayNumber;
        public final String timeSlot;
        public final String placeName;
        public final String description;
        public final String address;
        public final Double latitude;
        public final Double longitude;
        public final BigDecimal estimatedCost;

        public CreateItineraryItemRequest(
                Integer dayNumber,
                String timeSlot,
                String placeName,
                String description,
                BigDecimal estimatedCost) {
            this.dayNumber = dayNumber;
            this.timeSlot = timeSlot;
            this.placeName = placeName;
            this.description = description;
            this.address = null;
            this.latitude = null;
            this.longitude = null;
            this.estimatedCost = estimatedCost;
        }
    }

    public static class TripEventDto {
        public String eventType;
        public Long tripId;
        public String timestamp;
    }
}
