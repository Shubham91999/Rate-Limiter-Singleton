package com.example.RateLimiterSingleton.model;

import lombok.Value;

// This is a result object returned by rate limiter after each request

// Value -> Only getters and constructor, no setters making it immutable
@Value
public class RateLimitDecision {
    boolean allowed;
    int capacity;
    double refillPerSecond;
    long remainingTokens;
    long resetSecondsEstimate;
}
