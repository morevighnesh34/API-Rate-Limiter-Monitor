package com.ratelimiter.aspect;

import com.ratelimiter.annotation.RateLimit;
import com.ratelimiter.dao.RateLimitRuleDao;
import com.ratelimiter.dao.TrafficLogDao;
import com.ratelimiter.exception.RateLimitExceededException;
import com.ratelimiter.model.RateLimitRule;
import com.ratelimiter.model.TrafficLog;
import com.ratelimiter.store.RateLimitStore;
import com.ratelimiter.store.RateLimitStore.RateLimitDecision;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.ErrorResponse;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
public class RateLimitAspect {

    private static final Logger LOGGER = LoggerFactory.getLogger(RateLimitAspect.class);
    private static final int MAX_CLIENT_KEY_LENGTH = 128;

    private final RateLimitStore<String> rateLimitStore;
    private final RateLimitRuleDao rateLimitRuleDao;
    private final TrafficLogDao trafficLogDao;

    public RateLimitAspect(RateLimitStore<String> rateLimitStore,
                           RateLimitRuleDao rateLimitRuleDao,
                           TrafficLogDao trafficLogDao) {
        this.rateLimitStore = rateLimitStore;
        this.rateLimitRuleDao = rateLimitRuleDao;
        this.trafficLogDao = trafficLogDao;
    }

    @Around("@annotation(rateLimit)")
    public Object enforceRateLimit(ProceedingJoinPoint joinPoint, RateLimit rateLimit) throws Throwable {
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();
        ServletRequestAttributes attributes = requestAttributes instanceof ServletRequestAttributes servletAttributes
                ? servletAttributes
                : null;
        HttpServletRequest request = attributes != null ? attributes.getRequest() : null;
        HttpServletResponse response = attributes != null ? attributes.getResponse() : null;

        String endpoint = resolveEndpoint(rateLimit, request);
        String clientKey = resolveClientKey(request);
        String scopeKey = RateLimitStore.bucketKey(clientKey, endpoint);
        String requestMethod = request != null ? request.getMethod() : "UNKNOWN";

        RateLimitRule databaseRule = rateLimitRuleDao.findByEndpoint(endpoint).orElse(null);
        int maxRequests = databaseRule != null ? databaseRule.getLimitCount() : rateLimit.maxRequests();
        int windowSeconds = databaseRule != null ? databaseRule.getWindowSeconds() : rateLimit.windowSeconds();

        if (maxRequests <= 0 || windowSeconds <= 0) {
            throw new IllegalStateException("Invalid rate limit configuration for endpoint " + endpoint);
        }

        if (databaseRule != null && !databaseRule.isEnabled()) {
            rateLimitStore.releaseTrace(clientKey, scopeKey, windowSeconds);
            applyDisabledHeaders(response, maxRequests, windowSeconds);
            return proceedAndLog(
                    joinPoint,
                    response,
                    endpoint,
                    clientKey,
                    requestMethod,
                    0,
                    maxRequests,
                    windowSeconds,
                    "Rate limiting disabled by database rule"
            );
        }

        RateLimitDecision decision = rateLimitStore.tryAcquire(
                clientKey,
                scopeKey,
                maxRequests,
                windowSeconds
        );
        if (!decision.allowed()) {
            String reason = RateLimitStore.REASON_BLOCKED.equals(decision.reason())
                    ? "Client key is blocked"
                    : "Rate limit exceeded for endpoint " + endpoint;

            applyRateLimitHeaders(response, decision, true);

            TrafficLog blockedLog = buildLog(
                    endpoint,
                    clientKey,
                    requestMethod,
                    "BLOCKED",
                    429,
                    decision.requestCount(),
                    decision.maxRequests(),
                    (int) decision.windowSeconds(),
                    reason
            );
            persistLogSafely(blockedLog);

            throw new RateLimitExceededException(
                    reason,
                    endpoint,
                    clientKey,
                    decision.requestCount(),
                    decision.maxRequests(),
                    (int) decision.windowSeconds(),
                    decision.retryAfterSeconds()
            );
        }

        String allowedMessage = RateLimitStore.REASON_WHITELISTED.equals(decision.reason())
                ? "Client key is whitelisted"
                : "Request allowed";

        rateLimitStore.releaseTrace(clientKey, scopeKey, windowSeconds);
        applyRateLimitHeaders(response, decision, false);

        return proceedAndLog(
                joinPoint,
                response,
                endpoint,
                clientKey,
                requestMethod,
                decision.requestCount(),
                decision.maxRequests(),
                (int) decision.windowSeconds(),
                allowedMessage
        );
    }

    private Object proceedAndLog(ProceedingJoinPoint joinPoint,
                                 HttpServletResponse response,
                                 String endpoint,
                                 String clientKey,
                                 String requestMethod,
                                 int requestCount,
                                 int maxRequests,
                                 int windowSeconds,
                                 String message) throws Throwable {
        try {
            Object result = joinPoint.proceed();
            int httpStatus = resolveHttpStatus(result, response);
            persistLogSafely(buildLog(
                    endpoint,
                    clientKey,
                    requestMethod,
                    "ALLOWED",
                    httpStatus,
                    requestCount,
                    maxRequests,
                    windowSeconds,
                    message
            ));
            return result;
        } catch (Throwable throwable) {
            int httpStatus = resolveErrorStatus(throwable);
            String failureMessage = "Request allowed but failed: " + throwable.getClass().getSimpleName();
            persistLogSafely(buildLog(
                    endpoint,
                    clientKey,
                    requestMethod,
                    "ALLOWED",
                    httpStatus,
                    requestCount,
                    maxRequests,
                    windowSeconds,
                    failureMessage
            ));
            throw throwable;
        }
    }

    private TrafficLog buildLog(String endpoint,
                                String clientKey,
                                String requestMethod,
                                String status,
                                int httpStatus,
                                int requestCount,
                                int maxRequests,
                                int windowSeconds,
                                String message) {
        return new TrafficLog(
                endpoint,
                clientKey,
                requestMethod,
                status,
                httpStatus,
                requestCount,
                maxRequests,
                windowSeconds,
                message
        );
    }

    private void persistLogSafely(TrafficLog log) {
        try {
            trafficLogDao.insert(log);
        } catch (RuntimeException exception) {
            LOGGER.warn("Failed to persist traffic log for endpoint {}: {}", log.getEndpoint(), exception.getMessage());
        }
    }

    private void applyRateLimitHeaders(HttpServletResponse response,
                                       RateLimitDecision decision,
                                       boolean blocked) {
        if (response == null) {
            return;
        }

        int remaining = blocked ? 0 : Math.max(0, decision.maxRequests() - decision.requestCount());
        response.setHeader("X-RateLimit-Limit", Integer.toString(decision.maxRequests()));
        response.setHeader("X-RateLimit-Remaining", Integer.toString(remaining));
        response.setHeader("X-RateLimit-Window", Long.toString(decision.windowSeconds()));

        if (blocked) {
            response.setHeader("Retry-After", Long.toString(decision.retryAfterSeconds()));
        }
        if (RateLimitStore.REASON_WHITELISTED.equals(decision.reason())) {
            response.setHeader("X-RateLimit-Whitelisted", "true");
        }
    }

    private void applyDisabledHeaders(HttpServletResponse response, int maxRequests, int windowSeconds) {
        if (response == null) {
            return;
        }
        response.setHeader("X-RateLimit-Enabled", "false");
        response.setHeader("X-RateLimit-Limit", Integer.toString(maxRequests));
        response.setHeader("X-RateLimit-Window", Integer.toString(windowSeconds));
    }

    private String resolveEndpoint(RateLimit rateLimit, HttpServletRequest request) {
        if (StringUtils.hasText(rateLimit.endpoint())) {
            return rateLimit.endpoint().trim();
        }
        if (request == null) {
            throw new IllegalStateException("Rate limit endpoint could not be resolved without a request");
        }

        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (StringUtils.hasText(contextPath) && requestUri.startsWith(contextPath)) {
            requestUri = requestUri.substring(contextPath.length());
        }
        return StringUtils.hasText(requestUri) ? requestUri : "/";
    }

    private String resolveClientKey(HttpServletRequest request) {
        if (request == null) {
            return "anonymous";
        }

        String apiKey = request.getHeader("X-API-Key");
        if (StringUtils.hasText(apiKey)) {
            return limitLength(apiKey.trim());
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            int commaIndex = forwardedFor.indexOf(',');
            String firstAddress = commaIndex >= 0
                    ? forwardedFor.substring(0, commaIndex).trim()
                    : forwardedFor.trim();
            if (StringUtils.hasText(firstAddress)) {
                return limitLength(firstAddress);
            }
        }

        String remoteAddress = request.getRemoteAddr();
        if (StringUtils.hasText(remoteAddress)) {
            return limitLength(remoteAddress.trim());
        }
        return "unknown";
    }

    private String limitLength(String clientKey) {
        return clientKey.length() <= MAX_CLIENT_KEY_LENGTH
                ? clientKey
                : clientKey.substring(0, MAX_CLIENT_KEY_LENGTH);
    }

    private int resolveHttpStatus(Object result, HttpServletResponse response) {
        if (result instanceof ResponseEntity<?> responseEntity) {
            return responseEntity.getStatusCode().value();
        }
        if (response != null && response.getStatus() > 0) {
            return response.getStatus();
        }
        return 200;
    }

    private int resolveErrorStatus(Throwable throwable) {
        if (throwable instanceof ErrorResponse errorResponse) {
            return errorResponse.getStatusCode().value();
        }
        return 500;
    }
}
