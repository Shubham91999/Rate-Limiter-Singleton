package com.example.RateLimiterSingleton.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

// DTO for returning rate limiter stats form
// It will return a snapshot of all known API keys + their bucket status

@Data
@AllArgsConstructor
@NoArgsConstructor
public class StatsResponse {
    // key: apiKey, value: stats for that apikey, easy lookup with map
    private Map<String, KeyStats> stats;


    // Inner class KeyStats holds the numbers to be displayed on dashboards
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KeyStats {
        private String apiKey;
        private int capacity;
        private double refillPerSecond;
        private double tokens;
        private long allowed;
        private long blocked;
        private long lastSeenMillis;
    }
}
