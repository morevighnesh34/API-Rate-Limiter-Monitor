package com.ratelimiter.exception;

import com.ratelimiter.dto.ApiResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleRateLimitExceeded(
            RateLimitExceededException exception) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("endpoint", exception.getEndpoint());
        metadata.put("clientKey", exception.getClientKey());
        metadata.put("limit", exception.getLimitCount());
        metadata.put("windowSeconds", exception.getWindowSeconds());
        metadata.put("requestCount", exception.getRequestCount());
        metadata.put("remaining", 0);
        metadata.put("retryAfterSeconds", exception.getRetryAfterSeconds());

        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()));

        ApiResponse<Map<String, Object>> body = ApiResponse.error(
                HttpStatus.TOO_MANY_REQUESTS.value(),
                exception.getMessage(),
                metadata
        );

        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .headers(headers)
                .body(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(HttpStatus.BAD_REQUEST.value(), exception.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(NoSuchElementException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(HttpStatus.NOT_FOUND.value(), exception.getMessage()));
    }
}