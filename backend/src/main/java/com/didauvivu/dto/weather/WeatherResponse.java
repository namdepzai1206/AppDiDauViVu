package com.didauvivu.dto.weather;

public record WeatherResponse(
        String city,
        double temperatureCelsius,
        String description,
        int humidity,
        double windSpeed
) {}
