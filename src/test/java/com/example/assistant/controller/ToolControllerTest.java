package com.example.assistant.controller;

import com.example.assistant.security.ApiSecurityErrorHandler;
import com.example.assistant.security.SourceSecurityConfiguration;
import com.example.assistant.service.WeatherToolService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ToolController.class)
@Import({SourceSecurityConfiguration.class, ApiSecurityErrorHandler.class})
class ToolControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WeatherToolService weatherToolService;

    @Test
    void returnsWeatherToolResult() throws Exception {
        when(weatherToolService.lookup("Pune"))
                .thenReturn(new com.example.assistant.dto.WeatherResponse(
                        "Pune", "Partly cloudy", 28, "Sample data"));

        mockMvc.perform(get("/api/tools/weather").param("location", "Pune")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.location").value("Pune"))
                .andExpect(jsonPath("$.temperatureCelsius").value(28));
    }
}
