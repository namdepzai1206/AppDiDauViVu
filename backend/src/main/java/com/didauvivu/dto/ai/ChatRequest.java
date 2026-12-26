package com.didauvivu.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        Long tripId,
        @NotBlank @Size(max = 2000) String message
) {}
