# API Rate-Limiter & Real-Time Traffic Monitor

[![Java CI](https://github.com/morevighnesh123-ai/API-Rate-Limiter-Monitor/actions/workflows/ci.yml/badge.svg)](https://github.com/morevighnesh123-ai/API-Rate-Limiter-Monitor/actions/workflows/ci.yml)
[![Java 23](https://img.shields.io/badge/Java-23-orange?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/23/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Student:** Vighnesh More · **Roll No.:** C26073  
**Course:** MCA Semester 1 · MCA12 – Advanced Java  
**Stack:** Java 23, Spring Boot 3.5, Spring AOP, Spring JDBC (`JdbcTemplate`), MySQL 8, JSP/JSTL

## Problem Statement

Public APIs are easily overloaded by spam, bots, and brute-force requests. Adding rate-limit checks manually to every endpoint creates repetitive, error-prone code. This project uses Spring AOP to enforce sliding-window rate limits centrally, logs every allowed or blocked attempt to MySQL via `JdbcTemplate`, and exposes a session-protected JSP dashboard for live monitoring and rule/client control.

## Features

- Public user web portal at `/portal` with identity switcher, live knowledge search, OTP verification, member login, and summary report cards.
- Per-feature HTTP `429` blocked banners with the exact server reason and a live ticking `Retry-After` countdown.
- Four protected demo endpoints: `/api/login`, `/api/otp`, `/api/search`, `/api/export`.
- Sliding-window rate limiter backed by thread-safe `Map<String, List<Long>>` timestamps, per-endpoint windows, and blocked/whitelisted `Set<String>` values.
- Database-backed rules with immediate live updates, no application restart required.
- HTTP `429 Too Many Requests` responses with `Retry-After` and rate-limit metadata headers.
- Admin dashboard syncs summary cards, tracked/blocked/whitelisted client chips, and filtered traffic logs every 1.5 seconds without page reload.
- One-click **Unblock** actions on blocked client chips, plus admin login/session tracking and logout.
- Custom JSP status-badge tag for `ALLOWED` and `BLOCKED` traffic.

## Syllabus-to-Code Mapping

| Syllabus Area | Where It Is Implemented |
|---|---|
| Generics | `src/main/java/com/ratelimiter/dto/ApiResponse.java`, `src/main/java/com/ratelimiter/store/RateLimitStore.java`, `src/main/java/com/ratelimiter/util/TrafficLogAnalytics.java` |
| Collections | `src/main/java/com/ratelimiter/store/InMemoryRateLimitStore.java` (`Map<String, List<Long>>`, `Set<String>`), `src/main/java/com/ratelimiter/store/RateLimitStore.java` |
| Lambda Expressions | `src/main/java/com/ratelimiter/store/InMemoryRateLimitStore.java` (`removeIf`), `src/main/java/com/ratelimiter/util/TrafficLogAnalytics.java` (stream filter/sort/group), `src/main/java/com/ratelimiter/service/DemoApiService.java` (stream filter/sort) |
| JSP, Session, Custom Tag | `src/main/webapp/WEB-INF/views/login.jsp`, `src/main/webapp/WEB-INF/views/portal.jsp`, `src/main/webapp/WEB-INF/views/dashboard.jsp`, `src/main/java/com/ratelimiter/controller/AuthController.java`, `src/main/java/com/ratelimiter/controller/PortalController.java`, `src/main/java/com/ratelimiter/service/AdminAuthService.java`, `src/main/java/com/ratelimiter/tag/StatusBadgeTag.java`, `src/main/webapp/WEB-INF/tlds/ratelimiter.tld`, `src/main/java/com/ratelimiter/web/DashboardSummaryBean.java` |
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

GitHub Actions runs the same Maven verification and packages the WAR on pushes and pull requests through `.github/workflows/ci.yml`.

### 4. Start the Application

```powershell
mvn -B spring-boot:run
```

Open [http://localhost:8080/login](http://localhost:8080/login).

Open the public user portal (no admin login required) at [http://localhost:8080/portal](http://localhost:8080/portal).

**Seeded admin login:** username `admin` · password `Admin@123`

### 5. Build the WAR (Optional)

```powershell
mvn -B clean package
```

The WAR is generated at `target/rate-limiter.war`.

## REST Endpoints

### Web Views

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/portal` | Public user portal with real search, OTP, login, and report actions |
| `GET` | `/login` | Admin sign-in page |
| `GET` | `/admin/dashboard` | Session-protected live traffic monitor |

### Demo Endpoints (Rate-Limited)

| Method | Endpoint | Default Rule |
|---|---|---|
| `POST` | `/api/login` | 5 requests / 60 seconds |
| `POST` | `/api/otp` | 3 requests / 60 seconds |
| `GET` | `/api/search?q=...` | 20 requests / 60 seconds |
| `GET` | `/api/export` | 3 requests / 300 seconds |

Use `X-API-Key` to identify a client; otherwise the client IP is used. Sliding-window timestamps are tracked per client + endpoint, so one feature does not consume another feature's limit. Exceeding a limit marks the client key as blocked until the window expires, the admin unblocks/resets it, or the admin raises that endpoint's limit.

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
| `GET` | `/api/admin/dashboard/live` | Unified live dashboard payload: summary, client sets, and filtered logs (`status`, `endpoint`, `limit`) |

## Side-by-Side 2-Window Viva Demo Script

1. Start the app with `mvn -B spring-boot:run`. Open `http://localhost:8080/portal` in one browser window; it loads without admin login.
2. In a second window open `http://localhost:8080/admin/dashboard`; show that it redirects to `/login`, then sign in as `admin` / `Admin@123`.
3. In the portal, keep the identity switcher on `rahul_student`. Point out that requests send `X-API-Key: rahul_student`, while `Use My IP` omits the header for IP tracking.
4. Search for `Java`, `Spring`, `AOP`, or `JDBC` using the quick chips. Show matching result cards and watch the admin dashboard summary, client chips, and traffic table update within 1.5 seconds without reloading.
5. Send OTP four times in the portal (default limit is 3 per 60 seconds). On the fourth attempt, show the red **429 BLOCKED** banner with the exact server reason and ticking countdown.
6. In the admin **Blocked** client chips, point out `rahul_student` is now listed, and show the Blocked summary card incrementing. Click the chip's inline **Unblock** action.
7. Immediately retry the OTP action in the portal before the countdown ends: it succeeds, and the red banner disappears. Repeat the block and instead increase `/api/otp` max requests in the admin Rules table; the next portal retry succeeds immediately.
8. Switch the portal identity to `priya_guest` or `Use My IP` to demonstrate independent per-user vs. per-IP tracking. Try the Member Login form repeatedly to show the 5-per-60-second brute-force limit, and **Generate Report** to show the formatted report card and 3-per-5-minute limit.
9. In admin Client Controls, whitelist `rahul_student` and show that requests bypass the limit; remove it from the whitelist. Filter logs by `BLOCKED` and endpoint `/api/otp`, then click **Clear Logs**.
10. Finish by clicking **Logout** and showing the admin session is invalidated, while `/portal` remains publicly accessible.

## Local Verification & Git Checkpoint

Run these commands in your local PowerShell terminal from the project root:

```powershell
mvn -B test
mvn -B spring-boot:run
```

After stopping the server and verifying the two-window demo, commit the upgrade:

```powershell
git status --short
git add .
git commit -m "feat: add public user query portal and real-time admin monitoring sync"
```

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
  views/          login.jsp, portal.jsp, dashboard.jsp
  tlds/           ratelimiter.tld
src/main/resources/static/
  css/app.css     Minimalist responsive UI styles
  js/portal.js    Public user actions, identity switcher, 429 countdowns
  js/dashboard.js 1.5s live sync, inline unblock, rule/client/log controls
```

## License

MIT © 2026 Vighnesh More. See [LICENSE](LICENSE).
