# Rate Limiter Singleton

An in-memory, per-API-key rate limiter built with Spring Boot. It uses the **Token Bucket algorithm** and leverages Spring's singleton bean scope to maintain a single shared instance of the rate limiter across all requests.

Most textbooks teach Singleton with a private constructor and a static getInstance() method. That approach works, but in modern Java applications using Spring, Singleton is implemented differently. Spring's @Service annotation registers a class as a singleton-scoped bean by default, meaning the framework itself guarantees only one instance exists across the entire application. No private constructors, no static methods, no double-checked locking. I wanted to try this real-world, out-of-textbook approach to see how the pattern is actually used in production codebases.



## Tech Stack

- Java 21
- Spring Boot 3.4.2
- Maven (wrapper included)
- Lombok

## How It Works

Each API key gets its own token bucket. A bucket starts with a configurable number of tokens (default: 10) and refills at a configurable rate (default: 1 token/second). Every request to `/api/ping` consumes one token. When the bucket is empty, subsequent requests are rejected with HTTP 429 until tokens refill.

Buckets are stored in a `ConcurrentHashMap` inside the singleton `RateLimiterService`. All refill and consume operations on a bucket are synchronized to ensure thread safety.

## Project Structure

```
src/main/java/com/example/RateLimiterSingleton/
  RateLimiterSingletonApplication.java   -- Entry point
  controller/
    PingController.java                  -- GET /api/ping
    AdminController.java                 -- GET /api/admin/stats, POST /api/admin/limit
  model/
    BucketState.java                     -- Token bucket state per API key
    RateLimitDecision.java               -- Immutable result of a rate limit check
    SetLimitRequest.java                 -- DTO for the admin limit endpoint
    StatsResponse.java                   -- DTO for the admin stats endpoint
  service/
    RateLimiterService.java              -- Singleton service managing all buckets
```

## API Endpoints

### GET /api/ping

Consumes one token for the given API key. Requires the `X-API-KEY` header.

**Response headers** (always included):

| Header | Description |
|--------|-------------|
| `X-RateLimit-Capacity` | Maximum tokens for this key |
| `X-RateLimit-Refill-Per-Second` | Token refill rate |
| `X-RateLimit-Remaining` | Tokens remaining after this request |
| `X-RateLimit-Reset-Seconds` | Estimated seconds until next token is available |

**Status codes:**
- `200 OK` -- Request allowed, body is `pong`
- `400 Bad Request` -- Missing `X-API-KEY` header
- `429 Too Many Requests` -- Rate limit exceeded, includes `Retry-After` header

### GET /api/admin/stats

Returns a JSON snapshot of all tracked API keys with their bucket state, including capacity, current tokens, allowed/blocked counts, and last seen timestamp.

### POST /api/admin/limit

Sets custom rate limit configuration for a specific API key.

**Request body (JSON):**

```json
{
  "apiKey": "demo",
  "capacity": 5,
  "refillPerSecond": 2.0
}
```

Both `capacity` and `refillPerSecond` are optional. Only non-null fields are updated.

## Running the Project

**Prerequisites:** Java 21

```bash
./mvnw spring-boot:run
```

The application starts on port 8080.

## Running Tests

```bash
./mvnw test
```

## Usage Examples

### 1. Request without API key (400)

Calling `/api/ping` without the `X-API-KEY` header returns a 400 Bad Request.

```bash
curl -i http://localhost:8080/api/ping
```

![Missing API key returns 400](screenshots/ping_without_apikey.png)

### 2. Request with API key (200)

Providing a valid `X-API-KEY` header returns `pong` along with rate limit headers.

```bash
curl -i -H "X-API-KEY: demo" http://localhost:8080/api/ping
```

![Ping with API key](screenshots/ping_with_apikey.png)

### 3. Ping with a second user

A different API key gets its own independent bucket with default limits.

```bash
curl -i -H "X-API-KEY: user2" http://localhost:8080/api/ping
```

![Ping with user2](screenshots/ping_user2.png)

### 4. View stats for all API keys

Returns a JSON snapshot showing bucket state for every tracked key.

```bash
curl -s http://localhost:8080/api/admin/stats
```

![Admin stats JSON](screenshots/admin_stats_json.png)

### 5. Set custom limits for an API key

Use the admin endpoint to configure capacity and refill rate for a specific key.

```bash
curl -i -X POST http://localhost:8080/api/admin/limit \
  -H "Content-Type: application/json" \
  -d '{"apiKey":"demo","capacity":2,"refillPerSecond":0.0}'
```

![Setting custom limits](screenshots/cutsom_limits.png)

### 6. Rate limiting in action

With capacity set to 2 and refill rate 0.0, the first two requests succeed and the third is blocked with HTTP 429.

```bash
curl -i -H "X-API-KEY: demo" http://localhost:8080/api/ping
curl -i -H "X-API-KEY: demo" http://localhost:8080/api/ping
curl -i -H "X-API-KEY: demo" http://localhost:8080/api/ping
```

![Rate limiting in action](screenshots/rate_limiter_demo.png)

### 7. Final stats after all operations

The stats endpoint reflects allowed/blocked counts and token state across all keys.

![Final stats](screenshots/final_stats.png)

## Design Decisions

- **Singleton pattern**: `RateLimiterService` is a Spring `@Service` bean (singleton by default), so all controllers share the same instance and bucket map.
- **Token Bucket algorithm**: Tokens refill continuously based on elapsed time rather than a fixed schedule, providing smooth rate limiting.
- **Thread safety**: `ConcurrentHashMap` for bucket storage, `synchronized` blocks for refill and consume operations, and `volatile` fields for default configuration values.
- **Immutable responses**: `RateLimitDecision` is annotated with `@Value` (Lombok), making it immutable once created.

## Limitations

1. **No persistence**: All state lives in memory. Restarting the app resets every bucket, custom limit, and stat counter.
2. **Single instance only**: The Singleton guarantees one instance per JVM, not per cluster. Running multiple app instances behind a load balancer means each has its own separate bucket map.
3. **No authentication on admin endpoints**: Anyone can call the admin endpoints without credentials.
4. **Unbounded memory growth**: Every unique API key creates a bucket entry that is never removed. There is no eviction, TTL, or cleanup for stale keys.

This project is intended for learning purposes. In a production system, these limitations would be addressed by adding Redis for shared state, Spring Security for auth, and eviction policies for stale buckets.
