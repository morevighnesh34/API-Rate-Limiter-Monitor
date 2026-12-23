-- API Rate-Limiter & Real-Time Traffic Monitor
-- Phase 1 schema for MySQL 8.0+

CREATE DATABASE IF NOT EXISTS rate_limiter
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE rate_limiter;

CREATE TABLE IF NOT EXISTS rate_limit_rules (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    endpoint VARCHAR(255) NOT NULL,
    limit_count INT UNSIGNED NOT NULL,
    window_seconds INT UNSIGNED NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    description VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rate_limit_rules_endpoint (endpoint),
    CONSTRAINT chk_rate_limit_rules_limit_count CHECK (limit_count > 0),
    CONSTRAINT chk_rate_limit_rules_window_seconds CHECK (window_seconds > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS traffic_logs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    endpoint VARCHAR(255) NOT NULL,
    client_key VARCHAR(128) NOT NULL,
    request_method VARCHAR(10) NOT NULL DEFAULT 'GET',
    status VARCHAR(16) NOT NULL,
    http_status SMALLINT UNSIGNED NOT NULL,
    request_count INT UNSIGNED NOT NULL DEFAULT 0,
    limit_count INT UNSIGNED NULL,
    window_seconds INT UNSIGNED NULL,
    message VARCHAR(255) NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_traffic_logs_created_at (created_at),
    KEY idx_traffic_logs_endpoint_created_at (endpoint, created_at),
    KEY idx_traffic_logs_client_key_created_at (client_key, created_at),
    KEY idx_traffic_logs_status_created_at (status, created_at),
    CONSTRAINT chk_traffic_logs_status CHECK (status IN ('ALLOWED', 'BLOCKED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS admin_users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    last_login_at TIMESTAMP NULL DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_users_username (username)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

-- Idempotent demo rule seed data.
INSERT IGNORE INTO rate_limit_rules (endpoint, limit_count, window_seconds, enabled, description) VALUES
    ('/api/login', 5, 60, 1, 'Login attempts per client per minute'),
    ('/api/otp', 3, 60, 1, 'OTP requests per client per minute'),
    ('/api/search', 20, 60, 1, 'Search requests per client per minute'),
    ('/api/export', 3, 300, 1, 'Export requests per client per five minutes');

-- Demo admin: username "admin", password "Admin@123".
-- Hash format: pbkdf2_sha256$iterations$base64Salt$base64Hash
INSERT IGNORE INTO admin_users (username, password_hash, display_name, enabled) VALUES
    ('admin', 'pbkdf2_sha256$120000$1MLeHFJTCs2UeyfEal31tA==$rG1S7WXeiC9XdVo3CikMZD6Mi3i4IcAlZf2nzVDr9ys=', 'Vighnesh More', 1);
