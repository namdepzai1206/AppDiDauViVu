package com.didauvivu.dto.ai;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GenerateItineraryRequest(
        @NotBlank @Size(max = 200) String destination,
        @NotNull @Min(1) @Max(14) Integer days,
        @NotNull @DecimalMin("0") BigDecimal budget,
        LocalDate startDate,
        @Size(max = 500) String preferences
) {}
