package com.example.RateLimiterSingleton.controller;

import com.example.RateLimiterSingleton.model.RateLimitDecision;
import com.example.RateLimiterSingleton.service.RateLimiterService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PingController {

    // constructor injection
    private final RateLimiterService rateLimiterService;

    @GetMapping("/ping")
    public ResponseEntity<String> ping(@RequestHeader(value = "X-API-KEY", required = false) String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Missing required header: X-API-KEY");
        }
        // gets decision object for current apikey
        RateLimitDecision decision = rateLimiterService.tryConsume(apiKey);

        // creating headers object for attching response headers
        HttpHeaders headers = new HttpHeaders();
        // max tokens
        headers.add("X-RateLimit-Capacity", String.valueOf(decision.getCapacity()));
        // refill speed
        headers.add("X-RateLimit-Refill-Per-Second", String.valueOf(decision.getRefillPerSecond()));
        // remaining tokens after this req
        headers.add("X-RateLimit-Remaining", String.valueOf(decision.getRemainingTokens()));
        // estimated time untill next token, if blocked
        headers.add("X-RateLimit-Reset-Seconds", String.valueOf(decision.getResetSecondsEstimate()));

        // if blocked, send status code 429
        if (!decision.isAllowed()) {
            headers.add("Retry-After", String.valueOf(decision.getResetSecondsEstimate()));
            return new ResponseEntity<>("Rate limit exceeded", headers, HttpStatus.TOO_MANY_REQUESTS);
        }
        // if allowed
        return new ResponseEntity<>("pong", headers, HttpStatus.OK);

    }


}
