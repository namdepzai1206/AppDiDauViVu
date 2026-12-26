package com.didauvivu.dto.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/**
 * Untrusted AI JSON payload parsed from Gemini and validated before DB persistence.
 */
public record AiItineraryPayload(
        @NotBlank String title,
        @Min(-90) @Max(90) Double destinationLat,
        @Min(-180) @Max(180) Double destinationLon,
        @NotEmpty @Valid List<AiItineraryItem> items
) {
    public record AiItineraryItem(
            @NotNull @Min(1) Integer dayNumber,
            @NotBlank String timeSlot,
            @NotBlank String placeName,
            String description,
            String address,
            @Min(-90) @Max(90) Double latitude,
            @Min(-180) @Max(180) Double longitude,
            @DecimalMin("0") BigDecimal estimatedCost
    ) {}
}
