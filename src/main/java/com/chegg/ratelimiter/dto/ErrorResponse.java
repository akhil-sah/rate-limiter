package com.chegg.ratelimiter.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {
    private String error;
    private Integer retryAfterSeconds;

    public ErrorResponse(String error) {
        this.error = error;
    }

    public ErrorResponse(String error, Integer retryAfterSeconds) {
        this.error = error;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public Integer getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

    public void setRetryAfterSeconds(Integer retryAfterSeconds) {
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
