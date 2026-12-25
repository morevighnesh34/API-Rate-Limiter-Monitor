package com.ratelimiter.service;

import com.ratelimiter.dto.LoginRequest;
import com.ratelimiter.dto.OtpRequest;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DemoApiService {

    private static final List<Map<String, String>> SAMPLE_SEARCH_RESULTS = List.of(
            Map.of(
                    "id", "doc-01",
                    "title", "Spring AOP Interceptors",
                    "category", "Spring AOP",
                    "endpoint", "/api/login"
            ),
            Map.of(
                    "id", "doc-02",
                    "title", "Sliding Window Rate Limiting",
                    "category", "Rate Limiter",
                    "endpoint", "/api/otp"
            ),
            Map.of(
                    "id", "doc-03",
                    "title", "JdbcTemplate RowMapper Guide",
                    "category", "Spring JDBC",
                    "endpoint", "/api/search"
            ),
            Map.of(
                    "id", "doc-04",
                    "title", "Traffic Log Export Summary",
                    "category", "Reporting",
                    "endpoint", "/api/export"
            ),
            Map.of(
                    "id", "doc-05",
                    "title", "Admin Client Whitelist Controls",
                    "category", "Admin API",
                    "endpoint", "/api/admin/clients/whitelist"
            ),
            Map.of(
                    "id", "doc-06",
                    "title", "Java Collections & Lambda Expressions",
                    "category", "Advanced Java",
                    "endpoint", "/api/search"
            )
    );

    public Map<String, Object> simulateLogin(LoginRequest request) {
        String username = request != null && StringUtils.hasText(request.getUsername())
                ? request.getUsername().trim()
                : "guest";
        boolean authenticated = request != null
                && StringUtils.hasText(request.getUsername())
                && StringUtils.hasText(request.getPassword());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("username", username);
        result.put("authenticated", authenticated);
        result.put("status", authenticated ? "AUTHENTICATED" : "CREDENTIALS_REQUIRED");
        result.put("message", authenticated
                ? "Simulated login accepted for " + username
                : "Provide username and password to complete the simulated login check");
        return result;
    }

    public Map<String, Object> requestOtp(OtpRequest request) {
        String destination = request != null && StringUtils.hasText(request.getDestination())
                ? request.getDestination().trim()
                : "student@example.com";
        String maskedDestination = maskDestination(destination);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dispatched", true);
        result.put("destination", maskedDestination);
        result.put("expiresInSeconds", 300);
        result.put("message", "Simulated OTP dispatched to " + maskedDestination);
        return result;
    }

    public List<Map<String, String>> search(String query) {
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return SAMPLE_SEARCH_RESULTS.stream()
                .filter(item -> normalizedQuery.isEmpty() || item.values().stream()
                        .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(normalizedQuery)))
                .sorted(Comparator.comparing(item -> item.get("title")))
                .toList();
    }

    public Map<String, Object> exportReport() {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reportId", "RPT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        report.put("generatedAt", Instant.now().toString());
        report.put("status", "READY");
        report.put("format", "JSON summary");
        report.put("simulatedRecords", 1248);
        report.put("endpointsCovered", List.of("/api/login", "/api/otp", "/api/search", "/api/export"));
        report.put("message", "Lightweight simulated export summary");
        return report;
    }

    private String maskDestination(String destination) {
        int atIndex = destination.indexOf('@');
        if (atIndex > 0 && atIndex < destination.length() - 1) {
            String localPart = destination.substring(0, atIndex);
            String domain = destination.substring(atIndex + 1);
            String maskedLocal = localPart.length() == 1 ? "***" : localPart.charAt(0) + "***";
            return maskedLocal + "@" + domain;
        }

        String digits = destination.replaceAll("[^0-9]", "");
        if (digits.length() >= 4) {
            return "******" + digits.substring(digits.length() - 4);
        }

        return destination.length() <= 1 ? "***" : destination.charAt(0) + "***";
    }
}
