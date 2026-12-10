package com.example.assistant.service;

import com.example.assistant.dto.WeatherResponse;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;

@Service
public class WeatherToolService {

    private static final Map<String, WeatherResponse> SAMPLE_WEATHER = Map.of(
            "pune", new WeatherResponse("Pune", "Partly cloudy", 28,
                    "Demonstration data; this endpoint does not use a live weather provider."),
            "mumbai", new WeatherResponse("Mumbai", "Humid and cloudy", 30,
                    "Demonstration data; this endpoint does not use a live weather provider."),
            "delhi", new WeatherResponse("Delhi", "Sunny", 31,
                    "Demonstration data; this endpoint does not use a live weather provider.")
    );

    public WeatherResponse lookup(String location) {
        String key = location.trim().toLowerCase(Locale.ROOT);
        return SAMPLE_WEATHER.getOrDefault(key,
                new WeatherResponse(location.trim(), "Unavailable", 0,
                        "No sample forecast is configured for this location."));
    }
}
