package com.example.RateLimiterSingleton.controller;

import com.example.RateLimiterSingleton.service.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AdminControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RateLimiterService rateLimiterService;

    @BeforeEach
    void setup() {
        // deterministic defaults
        rateLimiterService.setDefaultLimits(10, 0.0);
    }

    @Test
    void statsReturnsJson() throws Exception {
        // create some activity
        rateLimiterService.tryConsume("stats-key");

        mockMvc.perform(get("/api/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.stats", notNullValue()));
    }

    @Test
    void setLimitUpdatesPerKeyLimit() throws Exception {
        String body = """
                {
                  "apiKey": "demo",
                  "capacity": 1,
                  "refillPerSecond": 0.0
                }
                """;

        mockMvc.perform(post("/api/admin/limit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Updated limits for apiKey=demo")));

        // demo should only allow 1 request now
        mockMvc.perform(get("/api/ping").header("X-API-KEY", "demo"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/ping").header("X-API-KEY", "demo"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void setLimitReturns400WhenApiKeyMissing() throws Exception {
        String body = """
                {
                  "capacity": 2,
                  "refillPerSecond": 1.0
                }
                """;

        mockMvc.perform(post("/api/admin/limit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("apiKey is required"));
    }
}
