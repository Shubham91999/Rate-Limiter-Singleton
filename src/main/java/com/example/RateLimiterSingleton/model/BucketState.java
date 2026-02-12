package com.example.RateLimiterSingleton.model;

import lombok.Getter;

// Internal state stored per API key
// Implementing Token Bucket algorithm

@Getter
public class BucketState {

    // config variables
    // volatile -> immediately visible to all threads
    private volatile int capacity; // max bucket tokens
    private volatile double refillPerSecond; // refill rate

    // Mutable state (guarded by synchronized(bucket) in service)
    private double tokens;
    private long lastRefillMillis;

    // Stats (guarded by synchronized(bucket))
    private long allowed;
    private long blocked;
    private long lastSeenMillis;

    public BucketState(int capacity, double refillPerSecond, long nowMillis) {
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;

        this.tokens = capacity; // start full
        this.lastRefillMillis = nowMillis;

        this.allowed = 0;
        this.blocked = 0;
        this.lastSeenMillis = nowMillis;
    }

    // Controlled updates (call under lock)
    public void updateCapacity(int capacity) {
        this.capacity = capacity;
    }

    public void updateRefillPerSecond(double refillPerSecond) {
        this.refillPerSecond = refillPerSecond;
    }

    // Call under lock
    public void refillIfNeeded(long nowMillis) {
        /*
        Tokens should refill over time, not only when you explicitly add tokens
         */
        if (nowMillis <= lastRefillMillis) return; // guard check

        long elapsedMillis = nowMillis - lastRefillMillis; // time between last refill and current
        double elapsedSeconds = elapsedMillis / 1000.0;

        double refillTokens = elapsedSeconds * refillPerSecond; // compute number of tokens to be added
        tokens = Math.min(capacity, tokens + refillTokens); // add token ensuring it doesnt overflow

        lastRefillMillis = nowMillis;
    }

    // Call under lock
    public boolean tryConsumeOne(long nowMillis) {
        /*
        If more than 1 token is available, then allow the request else block
         */
        lastSeenMillis = nowMillis;

        if (tokens >= 1.0) {
            tokens -= 1.0;
            allowed++;
            return true;
        }

        blocked++;
        return false;
    }

    // Call under lock
    public long estimateResetSeconds() {
        /*
        Decides when the next token will become available for blocked request
         */
        if (tokens >= 1.0) return 0;
        if (refillPerSecond <= 0) return Long.MAX_VALUE;

        double missing = 1.0 - tokens;
        return (long) Math.ceil(missing / refillPerSecond);
    }

    // Call under lock
    public void clampTokensToCapacity() {
        /*
        Ensuring total tokens will not exceed max capacity
         */
        tokens = Math.min(tokens, capacity);
        if (tokens < 0) tokens = 0;
    }
}
