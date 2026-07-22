package com.chegg.ratelimiter.controller;

import com.chegg.ratelimiter.dto.StatusResponse;
import com.chegg.ratelimiter.service.RateLimitResult;
import com.chegg.ratelimiter.service.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final RateLimiterService rateLimiterService;

    public ApiController(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    @GetMapping("/general")
    public ResponseEntity<Map<String, String>> general() {
        return ResponseEntity.ok(Map.of("message", "OK"));
    }

    @PostMapping("/submit")
    public ResponseEntity<Map<String, String>> submit() {
        return ResponseEntity.ok(Map.of("message", "OK"));
    }

    @GetMapping("/status")
    public ResponseEntity<StatusResponse> status(HttpServletRequest request) {
        String clientId = request.getHeader("X-API-Key");
        if (clientId == null || clientId.trim().isEmpty()) {
            clientId = request.getRemoteAddr();
        }
        String key = clientId + ":" + request.getRequestURI();
        
        // Get the current status for this endpoint
        RateLimitResult result = rateLimiterService.getStatus(key, 60, 60);

        return ResponseEntity.ok(new StatusResponse(60, result.getRemaining(), result.getResetAt()));
    }
}