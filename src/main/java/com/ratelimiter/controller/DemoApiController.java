package com.ratelimiter.controller;

import com.ratelimiter.annotation.RateLimit;
import com.ratelimiter.dto.ApiResponse;
import com.ratelimiter.dto.LoginRequest;
import com.ratelimiter.dto.OtpRequest;
import com.ratelimiter.service.DemoApiService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DemoApiController {

    private final DemoApiService demoApiService;

    public DemoApiController(DemoApiService demoApiService) {
        this.demoApiService = demoApiService;
    }

    @PostMapping("/login")
    @RateLimit(endpoint = "/api/login", maxRequests = 5, windowSeconds = 60)
    public ApiResponse<Map<String, Object>> login(@RequestBody(required = false) LoginRequest request) {
        return ApiResponse.success(
                "Simulated login check completed",
                demoApiService.simulateLogin(request)
        );
    }

    @PostMapping("/otp")
    @RateLimit(endpoint = "/api/otp", maxRequests = 3, windowSeconds = 60)
    public ApiResponse<Map<String, Object>> requestOtp(@RequestBody(required = false) OtpRequest request) {
        return ApiResponse.success(
                "Simulated OTP dispatch completed",
                demoApiService.requestOtp(request)
        );
    }

    @GetMapping("/search")
    @RateLimit(endpoint = "/api/search", maxRequests = 20, windowSeconds = 60)
    public ApiResponse<List<Map<String, String>>> search(
            @RequestParam(name = "q", required = false) String query) {
        List<Map<String, String>> results = demoApiService.search(query);
        String normalizedQuery = query == null ? "" : query.trim();
        String message = normalizedQuery.isEmpty()
                ? "Returned all sample search results"
                : "Search completed for query '" + normalizedQuery + "'";
        return ApiResponse.success(message, results);
    }

    @GetMapping("/export")
    @RateLimit(endpoint = "/api/export", maxRequests = 3, windowSeconds = 300)
    public ApiResponse<Map<String, Object>> export() {
        return ApiResponse.success(
                "Simulated export summary ready",
                demoApiService.exportReport()
        );
    }
}