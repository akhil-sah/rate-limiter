package com.chegg.ratelimiter.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
public class ApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private Clock clock;

    @BeforeEach
    void setUp() {
        // Fix time at Epoch 1000 seconds
        Instant fixedInstant = Instant.ofEpochSecond(1000);
        when(clock.instant()).thenReturn(fixedInstant);
        when(clock.getZone()).thenReturn(ZoneId.of("UTC"));
    }

    @Test
    void testWithinLimitPassesWithHeaders() throws Exception {
        mockMvc.perform(get("/api/general").header("X-API-Key", "client1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "20"))
                .andExpect(header().exists("X-RateLimit-Remaining"))
                .andExpect(header().exists("X-RateLimit-Reset"));
    }

    @Test
    void testExactNthRequestPassesAndNPlus1Returns429() throws Exception {
        String client = "client2";

        // /api/submit limit is 5
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-RateLimit-Remaining", String.valueOf(5 - i - 1)));
        }

        // 6th request
        mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.error").value("Too many requests"));
    }

    @Test
    void testTwoDifferentClientsHaveIndependentCounters() throws Exception {
        // Client A makes 5 requests to /api/submit
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/submit").header("X-API-Key", "clientA"))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/submit").header("X-API-Key", "clientA"))
                .andExpect(status().isTooManyRequests());

        // Client B should still be able to make requests
        mockMvc.perform(post("/api/submit").header("X-API-Key", "clientB"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "4"));
    }

    @Test
    void testWindowResets() throws Exception {
        String client = "client_reset";

        // Exhaust limit
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                .andExpect(status().isTooManyRequests());

        // Advance time by 61 seconds (past the 60s window)
        Instant fixedInstant = Instant.ofEpochSecond(1061);
        when(clock.instant()).thenReturn(fixedInstant);

        // Should be allowed again
        mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "4"));
    }

    @Test
    void testIndependentEndpoints() throws Exception {
        String client = "client_multi";

        // Exhaust /api/submit
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/submit").header("X-API-Key", client))
                .andExpect(status().isTooManyRequests());

        // /api/general should still work (limit 20)
        mockMvc.perform(get("/api/general").header("X-API-Key", client))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Remaining", "19"));
    }
}
