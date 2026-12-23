package com.ratelimiter.exception;

public class RateLimitExceededException extends RuntimeException {

    private final String endpoint;
    private final String clientKey;
    private final int requestCount;
    private final int limitCount;
    private final int windowSeconds;
    private final long retryAfterSeconds;

    public RateLimitExceededException(String message,
                                      String endpoint,
                                      String clientKey,
                                      int requestCount,
                                      int limitCount,
                                      int windowSeconds,
                                      long retryAfterSeconds) {
        super(message);
        this.endpoint = endpoint;
        this.clientKey = clientKey;
        this.requestCount = requestCount;
        this.limitCount = limitCount;
        this.windowSeconds = windowSeconds;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getClientKey() {
        return clientKey;
    }

    public int getRequestCount() {
        return requestCount;
    }

    public int getLimitCount() {
        return limitCount;
    }

    public int getWindowSeconds() {
        return windowSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}