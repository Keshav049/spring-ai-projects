package com.example.assistant.controller;

import com.example.assistant.dto.WeatherResponse;
import com.example.assistant.service.WeatherToolService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tools")
@Validated
public class ToolController {

    private final WeatherToolService weatherToolService;

    public ToolController(WeatherToolService weatherToolService) {
        this.weatherToolService = weatherToolService;
    }

    @GetMapping("/weather")
    public WeatherResponse weather(
            @RequestParam @NotBlank @Size(max = 100) String location
    ) {
        return weatherToolService.lookup(location);
    }
}
