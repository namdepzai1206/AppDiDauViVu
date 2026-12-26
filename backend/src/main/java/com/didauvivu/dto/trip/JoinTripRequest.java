package com.didauvivu.dto.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record JoinTripRequest(
        @NotBlank @Size(min = 6, max = 8) String inviteCode
) {}
