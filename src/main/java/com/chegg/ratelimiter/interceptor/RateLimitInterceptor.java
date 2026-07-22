package com.chegg.ratelimiter.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.chegg.ratelimiter.dto.ErrorResponse;
import com.chegg.ratelimiter.service.RateLimitResult;
import com.chegg.ratelimiter.service.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;

public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiterService rateLimiterService;
    private final int limit;
    private final int windowSizeSeconds;
    private final ObjectMapper objectMapper;
    private final boolean requireApiKey;

    public RateLimitInterceptor(RateLimiterService rateLimiterService, int limit, int windowSizeSeconds, ObjectMapper objectMapper, boolean requireApiKey) {
        this.rateLimiterService = rateLimiterService;
        this.limit = limit;
        this.windowSizeSeconds = windowSizeSeconds;
        this.objectMapper = objectMapper;
        this.requireApiKey = requireApiKey;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String clientId = request.getHeader("X-API-Key");
        if (requireApiKey && (clientId == null || clientId.trim().isEmpty())) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ErrorResponse errorResponse = new ErrorResponse("Missing X-API-Key header");
            response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
            return false;
        }

        if (clientId == null || clientId.trim().isEmpty()) {
            clientId = request.getRemoteAddr();
        }

        // Endpoint specific key using URI
        String key = clientId;

        RateLimitResult result = rateLimiterService.tryConsume(key, limit, windowSizeSeconds);

        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.getRemaining()));
        response.setHeader("X-RateLimit-Reset", String.valueOf(result.getResetAt()));

        if (!result.isAllowed()) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            
            int retryAfterSeconds = (int) Math.max(0, result.getResetAt() - Instant.now().getEpochSecond());
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));

            ErrorResponse errorResponse = new ErrorResponse("Too many requests", retryAfterSeconds);
            response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
            return false;
        }

        return true;
    }
}