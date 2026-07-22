package com.chegg.ratelimiter.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RateLimiterService {

    private final ConcurrentHashMap<String, WindowData> store = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiterService(Clock clock) {
        this.clock = clock;
    }

    private static class WindowData {
        final AtomicInteger count;
        final long windowStartEpochSecond;
        final long resetAtEpochSecond;

        WindowData(long windowStartEpochSecond, long resetAtEpochSecond, int initialCount) {
            this.windowStartEpochSecond = windowStartEpochSecond;
            this.resetAtEpochSecond = resetAtEpochSecond;
            this.count = new AtomicInteger(initialCount);
        }
    }

    public RateLimitResult tryConsume(String key, int limit, int windowSizeSeconds) {
        long currentEpochSecond = Instant.now(clock).getEpochSecond();
        long windowStartEpochSecond = (currentEpochSecond / windowSizeSeconds) * windowSizeSeconds;
        long resetAt = windowStartEpochSecond + windowSizeSeconds;

        WindowData currentData = store.compute(key, (k, existingData) -> {
            if (existingData == null || existingData.windowStartEpochSecond != windowStartEpochSecond) {
                return new WindowData(windowStartEpochSecond, resetAt, 1);
            } else {
                existingData.count.incrementAndGet();
                return existingData;
            }
        });

        int currentCount = currentData.count.get();
        boolean allowed = currentCount <= limit;
        int remaining = allowed ? limit - currentCount : 0;

        return new RateLimitResult(allowed, remaining, resetAt);
    }
    
    public RateLimitResult getStatus(String key, int limit, int windowSizeSeconds) {
        long currentEpochSecond = Instant.now(clock).getEpochSecond();
        long windowStartEpochSecond = (currentEpochSecond / windowSizeSeconds) * windowSizeSeconds;
        long resetAt = windowStartEpochSecond + windowSizeSeconds;

        WindowData data = store.get(key);
        if (data == null || data.windowStartEpochSecond != windowStartEpochSecond) {
            return new RateLimitResult(true, limit, resetAt);
        }
        
        int currentCount = data.count.get();
        boolean allowed = currentCount < limit;
        int remaining = Math.max(0, limit - currentCount);
        return new RateLimitResult(allowed, remaining, resetAt);
    }

    @Scheduled(fixedRate = 60000)
    public void cleanup() {
        long currentEpochSecond = Instant.now(clock).getEpochSecond();
        store.entrySet().removeIf(entry -> currentEpochSecond > entry.getValue().resetAtEpochSecond);
    }
}