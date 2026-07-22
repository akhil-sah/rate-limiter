# Spring Boot Rate Limiter

This project implements a configurable rate limiter in Java and Spring Boot from scratch, using Spring's `HandlerInterceptor` mechanism and the **Fixed Window Counter** algorithm.

## Setup and Run Instructions

**Prerequisites:** Java 17 and Maven.

1. **Clone the repository** (if not already done).
2. **Run the Application:**
   ```bash
   mvn spring-boot:run
   ```
   Alternatively, you can use the Maven Wrapper:
   ```bash
   ./mvnw spring-boot:run
   ```
3. **Run the Tests:**
   ```bash
   mvn test
   ```
   Or:
   ```bash
   ./mvnw test
   ```

The application will start on `http://localhost:8080`.

## Architecture & Design Choices

### 1. Interceptor vs Filter Choice

**Choice**: `HandlerInterceptor`

**Rationale**: `HandlerInterceptor` is tightly integrated into the Spring MVC request lifecycle. It executes after the `DispatcherServlet` maps a request to an appropriate handler but before the handler itself is invoked. This allows us to use Spring's robust path matching mechanism (e.g., `registry.addInterceptor(...).addPathPatterns("/api/general")`) to apply specific rate limits to different endpoints effortlessly without having to write custom URI parsing and matching logic inside a Filter. A `OncePerRequestFilter` executes earlier in the filter chain, making it more suited for global operations (like authentication) rather than endpoint-specific rules.

### 2. Algorithm Choice

**Choice**: Fixed Window Counter

**Rationale**: The Fixed Window Counter exactly matches the requirements of a `limit` and `windowSizeInSeconds`. It easily supports providing an exact `X-RateLimit-Reset` Unix epoch timestamp, as the window boundaries are absolute.

**Main Weakness**: The burst-at-boundary problem. If an endpoint allows 60 requests per 60 seconds, an attacker could send 60 requests at 0:59, and another 60 requests at 1:00. This effectively allows 120 requests in a 2-second span, heavily concentrating load and potentially bypassing the intent of smoothing out traffic spikes. In a scenario where backend resources (like a database or an expensive calculation) are highly constrained, this burst could cause temporary outages.

### 3. Memory Cleanup Strategy

The client state is managed in-memory using a `ConcurrentHashMap`. To prevent unbounded memory growth from obsolete IP addresses or API keys, a memory cleanup strategy is implemented using Spring's `@Scheduled` annotation.

- Each stored `WindowData` holds a `resetAtEpochSecond` representing when that specific window expires.
- A background scheduled task (`RateLimiterService.cleanup()`) runs every 60 seconds.
- It iterates through the `ConcurrentHashMap` and eagerly removes any entries where the current epoch time is strictly greater than the `resetAtEpochSecond`.
- This ensures that inactive clients are purged from memory, keeping the footprint minimal and predictable.

### 4. Distributed Extension (Architecture Thinking)

**Problem:** This implementation works only for a single JVM. If deployed across multiple server instances (e.g., 3 Spring Boot pods behind a load balancer), each instance would maintain its own isolated `ConcurrentHashMap`, meaning a client could theoretically hit the API `limit * 3` times.

**Redesign:** 
To make this work across multiple server instances, we would introduce a centralized external component, such as **Redis**.
1. We would replace the `ConcurrentHashMap` with a Redis Hash or simple Redis Keys (e.g., `rate_limit:clientA:/api/submit`).
2. We would use Redis's `INCR` operation combined with `EXPIRE` to atomically increment the counter and handle window resets.
3. For more advanced algorithms like Token Bucket, we would run a Lua script inside Redis to evaluate and decrement tokens atomically, avoiding race conditions between the pods.

### 5. AI Usage Explanation

**AI Tools Used**: Cursor (Claude / Gemini integration)
**Example Prompts**:
- *"How do I configure multiple HandlerInterceptors for different paths in Spring Boot?"*
- *"What is the best way to extract the epoch timestamp for a fixed 60-second window in Java?"*
**Where AI helped most**: AI significantly sped up the boilerplate generation for the DTOs (`StatusResponse`, `ErrorResponse`) and the `WebConfig` setup. It was also very useful in providing the mathematical formula for locking a timestamp to a fixed window boundary (`(current / window) * window`).
**Manual Corrections/Implementation**: I manually orchestrated the `@Scheduled` memory cleanup, ensuring that it was thread-safe and evaluated the correct `resetAtEpochSecond` boundary, removing the AI's initial naive suggestion of using a separate timestamp list. I also wrote and refined the integration tests manually to cover the exact N vs N+1 edge cases.
**Validation**: Validation was performed by writing integration tests with `MockMvc` and mocking the `Clock` bean to manipulate time, proving that the fixed window resets accurately and independent endpoints track state independently.

---

## Endpoints

| Endpoint | Limit | Window |
|-----------|-------|--------|
| `GET /api/general` | 20 | 60 sec |
| `POST /api/submit` | 5 | 60 sec |
| `GET /api/status` | 60 | 60 sec |

**Response Headers (Always present):**
- `X-RateLimit-Limit`
- `X-RateLimit-Remaining`
- `X-RateLimit-Reset`

**Error Response (429 Too Many Requests):**
Includes the `Retry-After` header.