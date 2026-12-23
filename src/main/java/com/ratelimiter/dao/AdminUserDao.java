package com.ratelimiter.dao;

import com.ratelimiter.model.AdminUser;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class AdminUserDao {

    private static final String SELECT_COLUMNS =
            "SELECT id, username, password_hash, display_name, enabled, last_login_at, created_at, updated_at "
                    + "FROM admin_users";

    private static final RowMapper<AdminUser> ROW_MAPPER = (rs, rowNum) -> {
        AdminUser user = new AdminUser();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setDisplayName(rs.getString("display_name"));
        user.setEnabled(rs.getBoolean("enabled"));

        Timestamp lastLoginAt = rs.getTimestamp("last_login_at");
        if (lastLoginAt != null) {
            user.setLastLoginAt(lastLoginAt.toLocalDateTime());
        }

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            user.setCreatedAt(createdAt.toLocalDateTime());
        }

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) {
            user.setUpdatedAt(updatedAt.toLocalDateTime());
        }
        return user;
    };

    private final JdbcTemplate jdbcTemplate;

    public AdminUserDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate must not be null");
    }

    public Optional<AdminUser> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        List<AdminUser> users = jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE username = ?",
                ROW_MAPPER,
                username
        );
        return users.stream().findFirst();
    }

    public Optional<AdminUser> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        List<AdminUser> users = jdbcTemplate.query(
                SELECT_COLUMNS + " WHERE id = ?",
                ROW_MAPPER,
                id
        );
        return users.stream().findFirst();
    }

    public List<AdminUser> findAll() {
        return jdbcTemplate.query(SELECT_COLUMNS + " ORDER BY username", ROW_MAPPER);
    }

    public int updateLastLogin(String username) {
        return jdbcTemplate.update(
                "UPDATE admin_users SET last_login_at = CURRENT_TIMESTAMP WHERE username = ?",
                username
        );
    }
}