package com.example.RateLimiterSingleton.controller;

import com.example.RateLimiterSingleton.service.RateLimiterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PingControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private RateLimiterService rateLimiterService;

    @BeforeEach
    void setup() {
        // make deterministic: 2 tokens, no refill
        rateLimiterService.setDefaultLimits(2, 0.0);
    }

    @Test
    void returns400WhenApiKeyMissing() throws Exception {
        mockMvc.perform(get("/api/ping"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Missing required header: X-API-KEY"));
    }

    @Test
    void returns200WhenAllowedAndIncludesRateLimitHeaders() throws Exception {
        mockMvc.perform(get("/api/ping").header("X-API-KEY", "demo"))
                .andExpect(status().isOk())
                .andExpect(content().string("pong"))
                .andExpect(header().string("X-RateLimit-Capacity", notNullValue()))
                .andExpect(header().string("X-RateLimit-Refill-Per-Second", notNullValue()))
                .andExpect(header().string("X-RateLimit-Remaining", notNullValue()))
                .andExpect(header().string("X-RateLimit-Reset-Seconds", notNullValue()));
    }

    @Test
    void returns429WhenBlocked() throws Exception {
        String key = "blocked-key";

        // 2 allowed
        mockMvc.perform(get("/api/ping").header("X-API-KEY", key))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/ping").header("X-API-KEY", key))
                .andExpect(status().isOk());

        // 3rd blocked
        mockMvc.perform(get("/api/ping").header("X-API-KEY", key))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().string("Rate limit exceeded"))
                .andExpect(header().string("Retry-After", notNullValue()));
    }
}
