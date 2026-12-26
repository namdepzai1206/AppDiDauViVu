package com.didauvivu.dto.auth;

import com.didauvivu.entity.UserEntity;

public record UserProfileResponse(
        Long id,
        String email,
        String fullName,
        String travelPreferences
) {
    public static UserProfileResponse from(UserEntity user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getTravelPreferences()
        );
    }
}
