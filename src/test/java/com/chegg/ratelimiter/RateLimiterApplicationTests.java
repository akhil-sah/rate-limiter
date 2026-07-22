package com.chegg.ratelimiter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RateLimiterApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void missingApiKeyReturns400() throws Exception {

		mockMvc.perform(get("/api/general"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void validApiKeyReturns200() throws Exception {

		mockMvc.perform(
						get("/api/general")
								.header("X-API-Key", "user1")
				)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value("OK"));
	}

	@Test
	void generalEndpointRateLimitExceeded() throws Exception {

		for (int i = 0; i < 20; i++) {
			mockMvc.perform(
					get("/api/general")
							.header("X-API-Key", "general-user")
			).andExpect(status().isOk());
		}

		mockMvc.perform(
						get("/api/general")
								.header("X-API-Key", "general-user")
				)
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.error").value("Too many requests"));
	}

	@Test
	void statusEndpointRateLimitExceeded() throws Exception {

		for (int i = 0; i < 60; i++) {
			mockMvc.perform(
					get("/api/status")
							.header("X-API-Key", "status-user")
			).andExpect(status().isOk());
		}

		mockMvc.perform(
						get("/api/status")
								.header("X-API-Key", "status-user")
				)
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.error").value("Too many requests"));
	}

	@Test
	void submitEndpointRateLimitExceeded() throws Exception {

		for (int i = 0; i < 5; i++) {
			mockMvc.perform(
					post("/api/submit")
							.header("X-API-Key", "submit-user")
			).andExpect(status().isOk());
		}

		mockMvc.perform(
						post("/api/submit")
								.header("X-API-Key", "submit-user")
				)
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.error").value("Too many requests"));
	}

	@Test
	void differentClientsHaveIndependentLimits() throws Exception {

		for (int i = 0; i < 20; i++) {
			mockMvc.perform(
					get("/api/general")
							.header("X-API-Key", "client1")
			);
		}

		mockMvc.perform(
				get("/api/general")
						.header("X-API-Key", "client1")
		).andExpect(status().isTooManyRequests());

		mockMvc.perform(
				get("/api/general")
						.header("X-API-Key", "client2")
		).andExpect(status().isOk());
	}

	@Test
	void sameClientHasDifferentLimitsPerEndpoint() throws Exception {

		for (int i = 0; i < 20; i++) {
			mockMvc.perform(
					get("/api/general")
							.header("X-API-Key", "same-user")
			);
		}

		mockMvc.perform(
				get("/api/general")
						.header("X-API-Key", "same-user")
		).andExpect(status().isTooManyRequests());

		mockMvc.perform(
				get("/api/status")
						.header("X-API-Key", "same-user")
		).andExpect(status().isOk());
	}

	@Test
	void rateLimitHeadersArePresent() throws Exception {

		mockMvc.perform(
						get("/api/general")
								.header("X-API-Key", "headers-user")
				)
				.andExpect(status().isOk())
				.andExpect(header().exists("X-RateLimit-Limit"))
				.andExpect(header().exists("X-RateLimit-Remaining"))
				.andExpect(header().exists("X-RateLimit-Reset"));
	}

	@Test
	void statusEndpointReturnsRateLimitInformation() throws Exception {

		mockMvc.perform(
						get("/api/status")
								.header("X-API-Key", "status-info")
				)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.limit").value(60))
				.andExpect(jsonPath("$.remaining").exists())
				.andExpect(jsonPath("$.resetAt").exists());
	}

	@Test
	void tooManyRequestsReturnsRetryAfter() throws Exception {

		for (int i = 0; i < 20; i++) {
			mockMvc.perform(
					get("/api/general")
							.header("X-API-Key", "retry-user")
			);
		}

		mockMvc.perform(
						get("/api/general")
								.header("X-API-Key", "retry-user")
				)
				.andExpect(status().isTooManyRequests())
				.andExpect(header().exists("Retry-After"))
				.andExpect(jsonPath("$.retryAfterSeconds").exists());
	}
}