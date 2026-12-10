package com.example.assistant.dto;

public record WeatherResponse(
        String location,
        String condition,
        int temperatureCelsius,
        String note
) {
}
