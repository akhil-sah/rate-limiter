package com.chegg.ratelimiter.model;

public class ClientWindow {

    private long windowStart;
    private int requestCount;

    public ClientWindow(long windowStart, int requestCount) {
        this.windowStart = windowStart;
        this.requestCount = requestCount;
    }

    public long getWindowStart() {
        return windowStart;
    }

    public void setWindowStart(long windowStart) {
        this.windowStart = windowStart;
    }

    public int getRequestCount() {
        return requestCount;
    }

    public void setRequestCount(int requestCount) {
        this.requestCount = requestCount;
    }

    public void incrementRequestCount() {
        this.requestCount++;
    }

    public void reset(long currentTime) {
        this.windowStart = currentTime;
        this.requestCount = 0;
    }
}