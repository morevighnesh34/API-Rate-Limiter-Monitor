package com.ratelimiter.dao;

import com.ratelimiter.model.TrafficLog;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class TrafficLogDao {

    private static final int MAX_QUERY_LIMIT = 500;

    private static final String SELECT_COLUMNS =
            "SELECT id, endpoint, client_key, request_method, status, http_status, request_count, "
                    + "limit_count, window_seconds, message, created_at FROM traffic_logs";

    private static final RowMapper<TrafficLog> ROW_MAPPER = (rs, rowNum) -> {
        TrafficLog log = new TrafficLog();
        log.setId(rs.getLong("id"));
        log.setEndpoint(rs.getString("endpoint"));
        log.setClientKey(rs.getString("client_key"));
        log.setRequestMethod(rs.getString("request_method"));
        log.setStatus(rs.getString("status"));
        log.setHttpStatus(rs.getInt("http_status"));
        log.setRequestCount(rs.getInt("request_count"));

        int limitCount = rs.getInt("limit_count");
        if (!rs.wasNull()) {
            log.setLimitCount(limitCount);
        }

        int windowSeconds = rs.getInt("window_seconds");
        if (!rs.wasNull()) {
            log.setWindowSeconds(windowSeconds);
        }

        log.setMessage(rs.getString("message"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            log.setCreatedAt(createdAt.toLocalDateTime());
        }
        return log;
    };

    private final JdbcTemplate jdbcTemplate;

    public TrafficLogDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    public int insert(TrafficLog log) {
        Objects.requireNonNull(log, "traffic log must not be null");
        return jdbcTemplate.update(
                "INSERT INTO traffic_logs "
                        + "(endpoint, client_key, request_method, status, http_status, request_count, "
                        + "limit_count, window_seconds, message) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                log.getEndpoint(),
                log.getClientKey(),
                log.getRequestMethod(),
                log.getStatus(),
                log.getHttpStatus(),
                log.getRequestCount(),
                log.getLimitCount(),
                log.getWindowSeconds(),
                log.getMessage()
        );
    }

    public List<TrafficLog> findRecent(int limit) {
        int safeLimit = normalizeLimit(limit);
        return jdbcTemplate.query(
                SELECT_COLUMNS + " ORDER BY created_at DESC, id DESC LIMIT " + safeLimit,
                ROW_MAPPER
        );
    }

    public List<TrafficLog> findByStatus(String status, int limit) {
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        int safeLimit = normalizeLimit(limit);
        return jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE status = ? ORDER BY created_at DESC, id DESC LIMIT " + safeLimit,
                ROW_MAPPER,
                normalizedStatus
        );
    }

    public long count() {
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM traffic_logs", Long.class);
        return total == null ? 0L : total;
    }

    public long countByStatus(String status) {
        if (status == null || status.isBlank()) {
            return 0L;
        }
        String normalizedStatus = status.trim().toUpperCase(Locale.ROOT);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM traffic_logs WHERE status = ?",
                Long.class,
                normalizedStatus
        );
        return total == null ? 0L : total;
    }

    public int clearAll() {
        return jdbcTemplate.update("DELETE FROM traffic_logs");
    }

    private int normalizeLimit(int limit) {
        return Math.max(1, Math.min(limit, MAX_QUERY_LIMIT));
    }
}