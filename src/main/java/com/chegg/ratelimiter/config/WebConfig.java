package com.chegg.ratelimiter.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.chegg.ratelimiter.interceptor.RateLimitInterceptor;
import com.chegg.ratelimiter.service.RateLimiterService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RateLimiterService rateLimiterService;
    private final ObjectMapper objectMapper;

    public WebConfig(RateLimiterService rateLimiterService, ObjectMapper objectMapper) {
        this.rateLimiterService = rateLimiterService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // GET /api/general -> 20 req / 60 sec
        registry.addInterceptor(new RateLimitInterceptor(rateLimiterService, 20, 60, objectMapper, true))
                .addPathPatterns("/api/general");

        // POST /api/submit -> 5 req / 60 sec
        registry.addInterceptor(new RateLimitInterceptor(rateLimiterService, 5, 60, objectMapper, true))
                .addPathPatterns("/api/submit");

        // GET /api/status -> 60 req / 60 sec (wait, for status we just return the rate limit status, but does the status endpoint itself have a rate limit? The doc says: "GET /api/status Returns the caller’s current rate limit state  60 req / 60 sec". So it IS rate limited.)
        // But wait, the status endpoint just returns state. The interceptor will consume a token for it too.
        registry.addInterceptor(new RateLimitInterceptor(rateLimiterService, 60, 60, objectMapper, true))
                .addPathPatterns("/api/status");
    }
}