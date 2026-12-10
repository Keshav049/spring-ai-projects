package com.example.assistant.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WeatherToolServiceTest {

    private final WeatherToolService service = new WeatherToolService();

    @Test
    void returnsConfiguredWeatherForKnownLocation() {
        var result = service.lookup("Pune");

        assertThat(result.location()).isEqualTo("Pune");
        assertThat(result.condition()).isEqualTo("Partly cloudy");
        assertThat(result.temperatureCelsius()).isEqualTo(28);
    }

    @Test
    void returnsUnavailableForUnknownLocation() {
        var result = service.lookup("Nanded");

        assertThat(result.condition()).isEqualTo("Unavailable");
        assertThat(result.temperatureCelsius()).isZero();
    }
}
