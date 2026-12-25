<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Public User Portal · API Rate-Limiter</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/app.css">
</head>
<body class="app-body portal-body" data-context-path="${pageContext.request.contextPath}">
<header class="topbar portal-topbar">
    <div class="brand">
        <span class="brand-mark">RL</span>
        <div>
            <h1>Public User Portal</h1>
            <p class="muted small">Real API actions · Rate-limited live</p>
        </div>
    </div>
    <div class="portal-nav">
        <a class="btn btn-ghost btn-small" href="${pageContext.request.contextPath}/admin/dashboard">Admin Monitor →</a>
        <div class="identity-switcher" aria-label="User identity switcher">
            <label for="identityPreset">Acting as</label>
            <select id="identityPreset">
                <option value="rahul_student">rahul_student · Student</option>
                <option value="priya_guest">priya_guest · Guest</option>
                <option value="custom">Custom identity…</option>
                <option value="ip">Use My IP</option>
            </select>
            <input id="customIdentity" type="text" placeholder="type a user id" maxlength="128"
                   spellcheck="false" autocomplete="off" hidden>
            <span id="identityBadge" class="chip mono">rahul_student</span>
        </div>
    </div>
</header>

<main class="container portal-container">
    <section class="panel portal-intro">
        <div>
            <p class="eyebrow">Two-window viva demo</p>
            <h2>Use the API like a real member</h2>
            <p class="muted small">Every action below calls the existing <code>@RateLimit</code>-protected endpoints. Switch identity to compare per-user and per-IP tracking.</p>
        </div>
        <span id="identityNotice" class="notice" role="status" aria-live="polite"></span>
    </section>

    <section class="feature-grid" aria-label="Public user features">
        <article class="panel feature-card" data-feature="search">
            <div class="feature-head">
                <div>
                    <h2>Knowledge Search</h2>
                    <p class="muted small">Search course notes and guides in real time.</p>
                </div>
                <code>GET /api/search</code>
            </div>
            <div class="rate-banner" data-block-banner hidden role="alert">
                <div class="rate-banner-title">
                    <span class="badge badge-blocked">429 BLOCKED</span>
                    <strong data-block-reason>Rate limit exceeded</strong>
                </div>
                <p class="rate-countdown" data-block-countdown>Blocked · Try again in 0s...</p>
            </div>
            <form id="searchForm" class="inline-form">
                <label class="sr-only" for="searchQuery">Search knowledge base</label>
                <input id="searchQuery" type="text" placeholder="Search Java, Spring, AOP, JDBC..." autocomplete="off">
                <button type="submit" class="btn btn-primary">Search</button>
            </form>
            <div class="chip-list quick-chips" aria-label="Quick searches">
                <button type="button" class="chip chip-button" data-search-chip="Java">Java</button>
                <button type="button" class="chip chip-button" data-search-chip="Spring">Spring</button>
                <button type="button" class="chip chip-button" data-search-chip="AOP">AOP</button>
                <button type="button" class="chip chip-button" data-search-chip="JDBC">JDBC</button>
            </div>
            <p id="searchStatus" class="feature-status muted small" aria-live="polite"></p>
            <div id="searchResults" class="result-list" aria-live="polite">
                <p class="muted small">Search for a topic or pick a quick chip to begin.</p>
            </div>
        </article>

        <article class="panel feature-card" data-feature="otp">
            <div class="feature-head">
                <div>
                    <h2>Send OTP Verification</h2>
                    <p class="muted small">Request a one-time code for an email or phone.</p>
                </div>
                <code>POST /api/otp</code>
            </div>
            <div class="rate-banner" data-block-banner hidden role="alert">
                <div class="rate-banner-title">
                    <span class="badge badge-blocked">429 BLOCKED</span>
                    <strong data-block-reason>Rate limit exceeded</strong>
                </div>
                <p class="rate-countdown" data-block-countdown>Blocked · Try again in 0s...</p>
            </div>
            <form id="otpForm" class="stack-tight">
                <div class="field">
                    <label for="otpDestination">Email or phone</label>
                    <input id="otpDestination" type="text" value="student@example.com"
                           placeholder="student@example.com or 9876543210" autocomplete="email" required>
                </div>
                <button type="submit" class="btn btn-primary">Send OTP</button>
            </form>
            <div id="otpResult" class="feature-result" aria-live="polite"></div>
        </article>

        <article class="panel feature-card" data-feature="login">
            <div class="feature-head">
                <div>
                    <h2>Member Login</h2>
                    <p class="muted small">Simulate login attempts to demonstrate brute-force protection.</p>
                </div>
                <code>POST /api/login</code>
            </div>
            <div class="rate-banner" data-block-banner hidden role="alert">
                <div class="rate-banner-title">
                    <span class="badge badge-blocked">429 BLOCKED</span>
                    <strong data-block-reason>Rate limit exceeded</strong>
                </div>
                <p class="rate-countdown" data-block-countdown>Blocked · Try again in 0s...</p>
            </div>
            <form id="loginForm" class="stack-tight">
                <div class="field">
                    <label for="loginUsername">Username</label>
                    <input id="loginUsername" type="text" value="rahul_student" autocomplete="username" required>
                </div>
                <div class="field">
                    <label for="loginPassword">Password</label>
                    <input id="loginPassword" type="password" value="demo-password" autocomplete="current-password" required>
                </div>
                <button type="submit" class="btn btn-primary">Sign in</button>
            </form>
            <div id="loginResult" class="feature-result" aria-live="polite"></div>
        </article>

        <article class="panel feature-card" data-feature="export">
            <div class="feature-head">
                <div>
                    <h2>Generate Summary Report</h2>
                    <p class="muted small">Create a formatted export report from the reporting endpoint.</p>
                </div>
                <code>GET /api/export</code>
            </div>
            <div class="rate-banner" data-block-banner hidden role="alert">
                <div class="rate-banner-title">
                    <span class="badge badge-blocked">429 BLOCKED</span>
                    <strong data-block-reason>Rate limit exceeded</strong>
                </div>
                <p class="rate-countdown" data-block-countdown>Blocked · Try again in 0s...</p>
            </div>
            <div class="feature-action-row">
                <button type="button" id="exportBtn" class="btn btn-primary">Generate Report</button>
            </div>
            <div id="exportResult" class="feature-result" aria-live="polite"></div>
        </article>
    </section>
</main>

<script src="${pageContext.request.contextPath}/js/portal.js"></script>
</body>
</html>
