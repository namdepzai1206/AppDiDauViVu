package com.didauvivu.data.remote.dto;

public final class AuthDtos {

    private AuthDtos() {}

    public static class RegisterRequest {
        public final String email;
        public final String password;
        public final String fullName;

        public RegisterRequest(String email, String password, String fullName) {
            this.email = email;
            this.password = password;
            this.fullName = fullName;
        }
    }

    public static class LoginRequest {
        public final String email;
        public final String password;

        public LoginRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static class UpdateProfileRequest {
        public final String fullName;
        public final String travelPreferences;

        public UpdateProfileRequest(String fullName, String travelPreferences) {
            this.fullName = fullName;
            this.travelPreferences = travelPreferences;
        }
    }

    public static class UserProfile {
        public Long id;
        public String email;
        public String fullName;
        public String travelPreferences;
    }

    public static class AuthResponse {
        public String token;
        public UserProfile user;
    }
}
