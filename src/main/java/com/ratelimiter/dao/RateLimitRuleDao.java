package com.ratelimiter.dao;

import com.ratelimiter.model.RateLimitRule;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class RateLimitRuleDao {

    private static final String SELECT_COLUMNS =
            "SELECT id, endpoint, limit_count, window_seconds, enabled, description, created_at, updated_at "
                    + "FROM rate_limit_rules";

    private static final RowMapper<RateLimitRule> ROW_MAPPER = (rs, rowNum) -> {
        RateLimitRule rule = new RateLimitRule();
        rule.setId(rs.getLong("id"));
        rule.setEndpoint(rs.getString("endpoint"));
        rule.setLimitCount(rs.getInt("limit_count"));
        rule.setWindowSeconds(rs.getInt("window_seconds"));
        rule.setEnabled(rs.getBoolean("enabled"));
        rule.setDescription(rs.getString("description"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            rule.setCreatedAt(createdAt.toLocalDateTime());
        }

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) {
            rule.setUpdatedAt(updatedAt.toLocalDateTime());
        }
        return rule;
    };

    private final JdbcTemplate jdbcTemplate;

    public RateLimitRuleDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    public Optional<RateLimitRule> findByEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return Optional.empty();
        }
        List<RateLimitRule> rules = jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE endpoint = ?",
                ROW_MAPPER,
                endpoint
        );
        return rules.stream().findFirst();
    }

    public Optional<RateLimitRule> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        List<RateLimitRule> rules = jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE id = ?",
                ROW_MAPPER,
                id
        );
        return rules.stream().findFirst();
    }

    public List<RateLimitRule> findAll() {
        return jdbcTemplate.query(SELECT_COLUMNS + " ORDER BY endpoint", ROW_MAPPER);
    }

    public int updateRule(String endpoint, int limitCount, int windowSeconds, boolean enabled) {
        return jdbcTemplate.update(
                "UPDATE rate_limit_rules "
                        + "SET limit_count = ?, window_seconds = ?, enabled = ? "
                        + "WHERE endpoint = ?",
                limitCount,
                windowSeconds,
                enabled,
                endpoint
        );
    }
}