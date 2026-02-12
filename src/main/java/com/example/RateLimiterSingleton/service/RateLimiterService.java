package com.example.RateLimiterSingleton.service;


import com.example.RateLimiterSingleton.model.BucketState;
import com.example.RateLimiterSingleton.model.RateLimitDecision;
import com.example.RateLimiterSingleton.model.StatsResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Slf4j -> logging support
// service -> Singleton scope ensured by Spring

@Slf4j
@Service
public class RateLimiterService {

    // thread-safe map -> ensures safe concurrent access in multi-threaded server
    private final ConcurrentHashMap<String, BucketState> buckets = new ConcurrentHashMap<>();

    // for every apiKey, bucket starts with 10 tokens
    private volatile int defaultCapacity = 10;

    // default token refill rate
    private volatile double defaultRefillPerSecond = 1.0;

    // called on every request
    public RateLimitDecision tryConsume (String apiKey) {
        long now = System.currentTimeMillis(); // current time

        // computeIfAbsent -> ensures only one bucket is created per key
        BucketState bucket = buckets.computeIfAbsent(
                apiKey,
                k -> new BucketState(defaultCapacity, defaultRefillPerSecond, now)
        );

        boolean allowed;
        int capacity;
        double refillRate;
        long remaining;
        long resetSeconds;

        // ensuring thread-safe behavior
        // refill + consume is atomic for this apikey
        synchronized (bucket) {
            bucket.refillIfNeeded(now);
            allowed = bucket.tryConsumeOne(now);

            capacity = bucket.getCapacity();
            refillRate = bucket.getRefillPerSecond();
            remaining = (long) Math.floor(bucket.getTokens());
            resetSeconds = bucket.estimateResetSeconds();
        }
        // wrapping in immutable decision object
        return new RateLimitDecision(allowed, capacity, refillRate, remaining, resetSeconds);
    }

    // method for setting custom limits for apikey
    public void setLimitsForKey(String apiKey, Integer capacity, Double refillPerSecond) {
        long now = System.currentTimeMillis();
        BucketState bucket = buckets.computeIfAbsent(
                apiKey,
                k -> new BucketState(defaultCapacity, defaultRefillPerSecond, now)
        );

        synchronized (bucket) {
            bucket.refillIfNeeded(now);
            // updating bucket capacity
            if (capacity != null){
                if (capacity <= 0) throw new IllegalArgumentException("capacity must be > 0");
                bucket.updateCapacity(capacity);
            }
            // updating refill rate
            if (refillPerSecond != null) {
                if (refillPerSecond < 0) throw new IllegalArgumentException("refillPerSecond must be >= 0");
                bucket.updateRefillPerSecond(refillPerSecond);
            }
            bucket.clampTokensToCapacity();
        }
    }

    // changing custom limits back to default
    public void setDefaultLimits(int capacity, double refillPerSecond) {
        if (capacity <= 0) throw new IllegalArgumentException("default capacity must be > 0");
        if (refillPerSecond < 0) throw new IllegalArgumentException("default refillPerSecond must be >= 0");

        this.defaultCapacity = capacity;
        this.defaultRefillPerSecond = refillPerSecond;
    }

    // Used by admin stats endpoint (dashboard)
    public StatsResponse getStatsSnapshot() {
        // key; apikey, value: stats
        Map<String, StatsResponse.KeyStats> snapshot = new ConcurrentHashMap<>();

        for (Map.Entry<String, BucketState> entry : buckets.entrySet()) {
            String key = entry.getKey();
            BucketState bucket = entry.getValue();

            synchronized (bucket) {
                StatsResponse.KeyStats s = new StatsResponse.KeyStats(
                        key,
                        bucket.getCapacity(),
                        bucket.getRefillPerSecond(),
                        bucket.getTokens(),
                        bucket.getAllowed(),
                        bucket.getBlocked(),
                        bucket.getLastSeenMillis()
                );
                snapshot.put(key, s);
            }
        }
        return new StatsResponse(snapshot);
    }
}
