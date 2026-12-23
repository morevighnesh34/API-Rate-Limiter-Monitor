# API Rate-Limiter & Real-Time Traffic Monitor

**Student:** Vighnesh More · **Roll No.:** C26073  
**Course:** MCA Semester 1 · MCA12 – Advanced Java  
**Stack:** Java 23, Spring Boot 3.5, Spring AOP, Spring JDBC (`JdbcTemplate`), MySQL 8, JSP/JSTL

## Problem Statement

Public APIs are easily overloaded by spam, bots, and brute-force requests. Adding rate-limit checks manually to every endpoint creates repetitive, error-prone code. This project uses Spring AOP to enforce sliding-window rate limits centrally, logs every allowed or blocked attempt to MySQL via `JdbcTemplate`, and exposes a session-protected JSP dashboard for live monitoring and rule/client control.

## Features

- Four protected demo endpoints: `/api/login`, `/api/otp`, `/api/search`, `/api/export`.
- Sliding-window rate limiter backed by thread-safe `Map<String, List<Long>>` timestamps and blocked/whitelisted `Set<String>` values.
- Database-backed rules with immediate live updates, no application restart required.
- HTTP `429 Too Many Requests` responses with `Retry-After` and rate-limit metadata headers.
- Admin login/session tracking, logout, traffic log filtering, and clear-logs control.
- Custom JSP status-badge tag for `ALLOWED` and `BLOCKED` traffic.

## Syllabus-to-Code Mapping

| Syllabus Area | Where It Is Implemented |
|---|---|
| Generics | `src/main/java/com/ratelimiter/dto/ApiResponse.java`, `src/main/java/com/ratelimiter/store/RateLimitStore.java`, `src/main/java/com/ratelimiter/util/TrafficLogAnalytics.java` |
| Collections | `src/main/java/com/ratelimiter/store/InMemoryRateLimitStore.java` (`Map<String, List<Long>>`, `Set<String>`), `src/main/java/com/ratelimiter/store/RateLimitStore.java` |
| Lambda Expressions | `src/main/java/com/ratelimiter/store/InMemoryRateLimitStore.java` (`removeIf`), `src/main/java/com/ratelimiter/util/TrafficLogAnalytics.java` (stream filter/sort/group), `src/main/java/com/ratelimiter/service/DemoApiService.java` (stream filter/sort) |
| JSP, Session, Custom Tag | `src/main/webapp/WEB-INF/views/login.jsp`, `src/main/webapp/WEB-INF/views/dashboard.jsp`, `src/main/java/com/ratelimiter/controller/AuthController.java`, `src/main/java/com/ratelimiter/service/AdminAuthService.java`, `src/main/java/com/ratelimiter/tag/StatusBadgeTag.java`, `src/main/webapp/WEB-INF/tlds/ratelimiter.tld`, `src/main/java/com/ratelimiter/web/DashboardSummaryBean.java` |
| Spring IoC / DI | Constructor injection in `src/main/java/com/ratelimiter/controller/`, `src/main/java/com/ratelimiter/service/`, `src/main/java/com/ratelimiter/dao/`, and `src/main/java/com/ratelimiter/aspect/RateLimitAspect.java` |
| Spring AOP | `src/main/java/com/ratelimiter/annotation/RateLimit.java`, `src/main/java/com/ratelimiter/aspect/RateLimitAspect.java`, `src/main/java/com/ratelimiter/exception/GlobalExceptionHandler.java` |
| Spring JDBC (`JdbcTemplate`) | `src/main/java/com/ratelimiter/dao/RateLimitRuleDao.java`, `src/main/java/com/ratelimiter/dao/TrafficLogDao.java`, `src/main/java/com/ratelimiter/dao/AdminUserDao.java`, `src/main/resources/application.properties`, `schema.sql` |
| Spring Boot REST | `src/main/java/com/ratelimiter/RateLimiterApplication.java`, `src/main/java/com/ratelimiter/controller/DemoApiController.java`, `src/main/java/com/ratelimiter/controller/AdminApiController.java`, `pom.xml` |

## Local Setup

### Prerequisites

- JDK 23
- Apache Maven 3.9+
- MySQL 8.0+
- Git

### 1. Create the Database

From the project root in PowerShell:

```powershell
Get-Content .\schema.sql -Raw | mysql -u root -p --default-character-set=utf8mb4
```

This creates the `rate_limiter` database, tables (`rate_limit_rules`, `traffic_logs`, `admin_users`), four demo rules, and the seeded admin account.

### 2. Configure Local MySQL Credentials

Copy the template and set your own MySQL password:

```powershell
Copy-Item .\src\main\resources\application-local.properties.example `
  .\src\main\resources\application-local.properties
```

Edit `src/main/resources/application-local.properties`. It is ignored by Git and must not be committed.

### 3. Run Tests

```powershell
mvn -B test
```

### 4. Start the Application

```powershell
mvn -B spring-boot:run
```

Open [http://localhost:8080/login](http://localhost:8080/login).

**Seeded admin login:** username `admin` · password `Admin@123`

### 5. Build the WAR (Optional)

```powershell
mvn -B clean package
```

The WAR is generated at `target/rate-limiter.war`.

## REST Endpoints

### Demo Endpoints (Rate-Limited)

| Method | Endpoint | Default Rule |
|---|---|---|
| `POST` | `/api/login` | 5 requests / 60 seconds |
| `POST` | `/api/otp` | 3 requests / 60 seconds |
| `GET` | `/api/search?q=...` | 20 requests / 60 seconds |
| `GET` | `/api/export` | 3 requests / 300 seconds |

Use `X-API-Key` to identify a client; otherwise the client IP is used.

### Admin APIs

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/admin/rules` | List rate-limit rules |
| `PUT` | `/api/admin/rules/{id}` | Update `maxRequests`, `windowSeconds`, `enabled` |
| `GET` | `/api/admin/logs` | Filter logs by `status`, `endpoint`, `clientKey`; includes summary counts |
| `DELETE` | `/api/admin/logs` | Clear traffic logs |
| `POST` | `/api/admin/clients/reset` | Clear window timestamps and unblock a client |
| `POST` | `/api/admin/clients/whitelist` | Add client to whitelist |
| `DELETE` | `/api/admin/clients/whitelist` | Remove client from whitelist |
| `GET` | `/api/admin/clients/status` | View tracked, blocked, and whitelisted clients |

## Two-Minute Viva Demo Script

1. Open `http://localhost:8080/admin/dashboard` in a private window and show that it redirects to `/login`.
2. Sign in as `admin` / `Admin@123`. Point out the session-backed admin name and logout button.
3. Show the summary cards and the custom `<rl:statusBadge>` tag in the Traffic Logs table.
4. In **Live Viva Demo Tester**, keep `X-API-Key` as `viva-demo` and click `POST /api/otp` four times: observe `200 OK`, `200 OK`, `200 OK`, then `429 Too Many Requests`, with live remaining count and `Retry-After`.
5. In **Client Controls**, click **Reset / Unblock**. Run `/api/otp` once more and show that it succeeds immediately.
6. Edit the `/api/otp` rule to `maxRequests = 1`, save, reset the client, then run `/api/otp` twice: second request returns `429` without restarting the app.
7. Whitelist `viva-demo` and show that requests bypass the limit; remove it from the whitelist.
8. Filter logs by `BLOCKED`, show the custom badges, then click **Clear Logs**. Finish by clicking **Logout** and showing the session is invalidated.

## Project Structure

```text
src/main/java/com/ratelimiter/
  annotation/     @RateLimit annotation
  aspect/         AOP interceptor and 429 enforcement
  controller/     REST APIs + JSP login/dashboard controllers
  dao/            JdbcTemplate DAOs and RowMappers
  dto/            ApiResponse<T> and request/response DTOs
  exception/      RateLimitExceededException + global handler
  model/          RateLimitRule, TrafficLog, AdminUser
  service/        Authentication, demo API, and admin control services
  store/          Generic RateLimitStore<K> and in-memory implementation
  tag/            Custom JSP StatusBadgeTag
  util/           Wildcard traffic log analytics
  web/            DashboardSummaryBean and session principal
src/main/webapp/WEB-INF/
  views/          login.jsp, dashboard.jsp
  tlds/           ratelimiter.tld
src/main/resources/static/
  css/app.css     Minimalist responsive UI styles
  js/dashboard.js Live demo, rule, client, and log controls
```