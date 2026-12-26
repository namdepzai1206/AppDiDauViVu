package com.didauvivu.service;

import com.didauvivu.dto.weather.WeatherResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class WeatherService {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public WeatherService(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${app.openweather.base-url:https://api.openweathermap.org/data/2.5}") String baseUrl,
            @Value("${app.openweather.api-key:}") String apiKey) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
    }

    @Cacheable(value = "weather", key = "#city.trim().toLowerCase()")
    public WeatherResponse getCurrentWeatherByCity(String city) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("OPENWEATHER_API_KEY is not configured on server");
        }

        String raw = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/weather")
                        .queryParam("q", city.trim())
                        .queryParam("appid", apiKey)
                        .queryParam("units", "metric")
                        .queryParam("lang", "vi")
                        .build())
                .retrieve()
                .body(String.class);

        try {
            JsonNode root = objectMapper.readTree(raw);
            String name = root.path("name").asText(city.trim());
            double temp = root.path("main").path("temp").asDouble();
            int humidity = root.path("main").path("humidity").asInt();
            double wind = root.path("wind").path("speed").asDouble();
            String desc = root.path("weather").path(0).path("description").asText("Không rõ");
            return new WeatherResponse(name, temp, desc, humidity, wind);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse OpenWeatherMap response", ex);
        }
    }
}
