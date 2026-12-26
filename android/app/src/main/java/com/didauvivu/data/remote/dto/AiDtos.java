package com.didauvivu.data.remote.dto;

import java.math.BigDecimal;
import java.util.List;

public final class AiDtos {

    private AiDtos() {}

    public static class GenerateItineraryRequest {
        public final String destination;
        public final Integer days;
        public final BigDecimal budget;
        public final String startDate;
        public final String preferences;

        public GenerateItineraryRequest(String destination, Integer days, BigDecimal budget, String startDate, String preferences) {
            this.destination = destination;
            this.days = days;
            this.budget = budget;
            this.startDate = startDate;
            this.preferences = preferences;
        }
    }

    public static class ChatRequest {
        public final Long tripId;
        public final String message;

        public ChatRequest(Long tripId, String message) {
            this.tripId = tripId;
            this.message = message;
        }
    }

    public static class ChatMessageResponse {
        public Long id;
        public Long tripId;
        public String senderRole;
        public String content;
        public String createdAt;
    }

    public static class ItineraryItemResponse {
        public Long id;
        public Long tripId;
        public Integer dayNumber;
        public String timeSlot;
        public String placeName;
        public String description;
        public String address;
        public Double latitude;
        public Double longitude;
        public BigDecimal estimatedCost;
        public Integer sortOrder;
        public String updatedAt;
    }

    public static class TripDetailResponse {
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
        public String myRole;
        public List<ItineraryItemResponse> itinerary;
    }
}
