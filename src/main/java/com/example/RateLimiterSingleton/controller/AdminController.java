package com.example.RateLimiterSingleton.controller;

import com.example.RateLimiterSingleton.model.RateLimitDecision;
import com.example.RateLimiterSingleton.model.SetLimitRequest;
import com.example.RateLimiterSingleton.model.StatsResponse;
import com.example.RateLimiterSingleton.service.RateLimiterService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    // constructor injection
    private final RateLimiterService rateLimiterService;

    // Getting snapshot for stats display
    @GetMapping("/stats")
    public ResponseEntity<StatsResponse> stats() {
        // gets stats for api keys
        return ResponseEntity.ok(rateLimiterService.getStatsSnapshot());
    }

    @PostMapping("/limit")
    public ResponseEntity<String> setLimit(@RequestBody SetLimitRequest request) {

        // Basic validation
        if (request.getApiKey() == null || request.getApiKey().isBlank()) {
            return ResponseEntity.badRequest().body("apiKey is required");
        }

        // Only updates fields that are present (non-null)
        rateLimiterService.setLimitsForKey(
                request.getApiKey(),
                request.getCapacity(),
                request.getRefillPerSecond()
        );

        return ResponseEntity.ok("Updated limits for apiKey=" + request.getApiKey());
    }
}
