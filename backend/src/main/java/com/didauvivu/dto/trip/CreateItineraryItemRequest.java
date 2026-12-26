package com.didauvivu.dto.trip;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateItineraryItemRequest(
        @NotNull @Min(1) Integer dayNumber,
        @NotBlank @Pattern(regexp = "MORNING|NOON|AFTERNOON|EVENING") String timeSlot,
        @NotBlank @Size(max = 200) String placeName,
        @Size(max = 1000) String description,
        @Size(max = 300) String address,
        @Min(-90) @Max(90) Double latitude,
        @Min(-180) @Max(180) Double longitude,
        @DecimalMin("0") BigDecimal estimatedCost
) {}
