package com.example.RateLimiterSingleton.model;

import lombok.Data;

// Request body DTO used by Admin endpoint

// Data -> generates getters, setters, and other methods
@Data
public class SetLimitRequest {
    private String apiKey;
    private Integer capacity;        // optional
    private Double refillPerSecond;  // optional
}
