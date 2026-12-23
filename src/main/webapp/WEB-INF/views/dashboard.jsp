<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="rl" uri="http://ratelimiter.local/tags" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Traffic Monitor · API Rate-Limiter</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/app.css">
</head>
<body class="app-body" data-context-path="${pageContext.request.contextPath}">
<jsp:useBean id="dashboardSummary" class="com.ratelimiter.web.DashboardSummaryBean" scope="request" />

<header class="topbar">
    <div class="brand">
        <span class="brand-mark">RL</span>
        <div>
            <h1>API Rate-Limiter</h1>
            <p class="muted small">Real-Time Traffic Monitor</p>
        </div>
    </div>
    <div class="session-box">
        <div class="session-user">
            <span class="muted small">Signed in as</span>
            <strong><c:out value="${sessionScope.authenticatedAdmin.displayName}"/></strong>
            <span class="mono small muted"><c:out value="${sessionScope.authenticatedAdmin.username}"/></span>
        </div>
        <form method="post" action="${pageContext.request.contextPath}/logout">
            <button type="submit" class="btn btn-ghost btn-small">Logout</button>
        </form>
    </div>
</header>

<main class="container">
    <section class="summary-grid" aria-label="Traffic summary">
        <article class="metric-card">
            <span class="metric-label">Total requests</span>
            <strong class="metric-value" data-summary="total"><jsp:getProperty name="dashboardSummary" property="totalRequests" /></strong>
        </article>
        <article class="metric-card metric-allowed">
            <span class="metric-label">Allowed</span>
            <strong class="metric-value" data-summary="allowed"><jsp:getProperty name="dashboardSummary" property="allowedCount" /></strong>
        </article>
        <article class="metric-card metric-blocked">
            <span class="metric-label">Blocked</span>
            <strong class="metric-value" data-summary="blocked"><jsp:getProperty name="dashboardSummary" property="blockedCount" /></strong>
        </article>
        <article class="metric-card">
            <span class="metric-label">Active tracked clients</span>
            <strong class="metric-value" data-summary="activeClients"><jsp:getProperty name="dashboardSummary" property="activeTrackedClients" /></strong>
        </article>
    </section>

    <section class="panel">
        <div class="panel-header">
            <div>
                <h2>Live Viva Demo Tester</h2>
                <p class="muted small">Fire requests directly at the protected endpoints with your chosen client key.</p>
            </div>
            <div class="field-inline">
                <label for="demoClientKey">X-API-Key</label>
                <input id="demoClientKey" type="text" value="viva-demo" spellcheck="false" autocomplete="off">
            </div>
        </div>

        <div class="demo-actions">
            <button type="button" class="btn" data-demo-action="login">POST /api/login</button>
            <button type="button" class="btn" data-demo-action="otp">POST /api/otp</button>
            <button type="button" class="btn" data-demo-action="search">GET /api/search</button>
            <button type="button" class="btn" data-demo-action="export">GET /api/export</button>
        </div>

        <div class="demo-result" aria-live="polite">
            <div class="demo-result-head">
                <span id="demoHttpBadge" class="badge badge-idle">WAITING</span>
                <code id="demoEndpoint">No request sent yet</code>
            </div>
            <p id="demoMessage" class="muted demo-message">Choose an endpoint to start the live demo.</p>
            <div class="demo-meta">
                <span id="demoRemaining">Remaining: —</span>
                <span id="demoRetry">Retry-After: —</span>
            </div>
        </div>

        <ul id="demoHistory" class="demo-history" aria-label="Recent demo requests"></ul>
    </section>

    <section class="panel">
        <div class="panel-header">
            <div>
                <h2>Rules &amp; Client Controls</h2>
                <p class="muted small">Edits apply immediately without restarting the application.</p>
            </div>
            <span id="ruleNotice" class="notice" role="status" aria-live="polite"></span>
        </div>

        <div class="table-wrap">
            <table class="data-table rules-table">
                <thead>
                <tr>
                    <th>Endpoint</th>
                    <th>Max requests</th>
                    <th>Window (s)</th>
                    <th>Enabled</th>
                    <th class="text-right">Action</th>
                </tr>
                </thead>
                <tbody id="rulesTableBody">
                <c:forEach items="${rules}" var="rule">
                    <tr data-rule-row data-rule-id="${rule.id}">
                        <td><code><c:out value="${rule.endpoint}"/></code></td>
                        <td>
                            <input class="input-sm rule-limit" type="number" min="1"
                                   aria-label="Max requests" value="${rule.limitCount}">
                        </td>
                        <td>
                            <input class="input-sm rule-window" type="number" min="1"
                                   aria-label="Window seconds" value="${rule.windowSeconds}">
                        </td>
                        <td>
                            <c:choose>
                                <c:when test="${rule.enabled}">
                                    <input class="rule-enabled" type="checkbox" checked aria-label="Rule enabled">
                                </c:when>
                                <c:otherwise>
                                    <input class="rule-enabled" type="checkbox" aria-label="Rule enabled">
                                </c:otherwise>
                            </c:choose>
                        </td>
                        <td class="text-right">
                            <button type="button" class="btn btn-small save-rule-btn">Save</button>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>

        <div class="client-controls">
            <div class="client-input-group">
                <label for="clientControlKey">Client key</label>
                <input id="clientControlKey" type="text" value="viva-demo" spellcheck="false" autocomplete="off">
            </div>
            <div class="button-row">
                <button type="button" class="btn btn-small" id="resetClientBtn">Reset / Unblock</button>
                <button type="button" class="btn btn-small" id="whitelistClientBtn">Whitelist</button>
                <button type="button" class="btn btn-small btn-ghost" id="unwhitelistClientBtn">Remove whitelist</button>
            </div>
            <span id="clientNotice" class="notice" role="status" aria-live="polite"></span>
        </div>

        <div class="client-sets">
            <div>
                <h3>Tracked <span id="trackedCount" class="count-pill">${fn:length(clientStatus.trackedKeys)}</span></h3>
                <div id="trackedClients" class="chip-list">
                    <c:forEach items="${clientStatus.trackedKeys}" var="key">
                        <span class="chip mono"><c:out value="${key}"/></span>
                    </c:forEach>
                    <c:if test="${empty clientStatus.trackedKeys}">
                        <span class="muted small">None</span>
                    </c:if>
                </div>
            </div>
            <div>
                <h3>Blocked <span id="blockedCount" class="count-pill">${fn:length(clientStatus.blockedKeys)}</span></h3>
                <div id="blockedClients" class="chip-list">
                    <c:forEach items="${clientStatus.blockedKeys}" var="key">
                        <span class="chip chip-blocked mono"><c:out value="${key}"/></span>
                    </c:forEach>
                    <c:if test="${empty clientStatus.blockedKeys}">
                        <span class="muted small">None</span>
                    </c:if>
                </div>
            </div>
            <div>
                <h3>Whitelisted <span id="whitelistedCount" class="count-pill">${fn:length(clientStatus.whitelistedKeys)}</span></h3>
                <div id="whitelistedClients" class="chip-list">
                    <c:forEach items="${clientStatus.whitelistedKeys}" var="key">
                        <span class="chip chip-allowed mono"><c:out value="${key}"/></span>
                    </c:forEach>
                    <c:if test="${empty clientStatus.whitelistedKeys}">
                        <span class="muted small">None</span>
                    </c:if>
                </div>
            </div>
        </div>
    </section>

    <section class="panel">
        <div class="panel-header">
            <div>
                <h2>Traffic Logs</h2>
                <p class="muted small"><span class="live-dot"></span> Live monitor · refreshes every 5 seconds</p>
            </div>
            <div class="filter-row">
                <label class="sr-only" for="statusFilter">Filter by status</label>
                <select id="statusFilter">
                    <option value="ALL" ${selectedStatus == 'ALL' ? 'selected' : ''}>All statuses</option>
                    <option value="ALLOWED" ${selectedStatus == 'ALLOWED' ? 'selected' : ''}>ALLOWED</option>
                    <option value="BLOCKED" ${selectedStatus == 'BLOCKED' ? 'selected' : ''}>BLOCKED</option>
                </select>
                <label class="sr-only" for="endpointFilter">Filter by endpoint</label>
                <select id="endpointFilter">
                    <option value="ALL" ${selectedEndpoint == 'ALL' ? 'selected' : ''}>All endpoints</option>
                    <c:forEach items="${rules}" var="rule">
                        <option value="${fn:escapeXml(rule.endpoint)}"
                                ${selectedEndpoint == rule.endpoint ? 'selected' : ''}>
                            <c:out value="${rule.endpoint}"/>
                        </option>
                    </c:forEach>
                </select>
                <button type="button" class="btn btn-small" id="refreshLogsBtn">Refresh</button>
                <button type="button" class="btn btn-small btn-danger" id="clearLogsBtn">Clear Logs</button>
            </div>
        </div>

        <div class="logs-meta">
            <span id="logsNotice" class="notice" role="status" aria-live="polite"></span>
        </div>

        <div class="table-wrap logs-scroll">
            <table class="data-table logs-table">
                <thead>
                <tr>
                    <th>Time</th>
                    <th>Endpoint</th>
                    <th>Client</th>
                    <th>Method</th>
                    <th>Status</th>
                    <th>HTTP</th>
                    <th>Count / Limit</th>
                    <th>Message</th>
                </tr>
                </thead>
                <tbody id="logsTableBody">
                <c:choose>
                    <c:when test="${empty logs}">
                        <tr>
                            <td colspan="8" class="empty-cell">No traffic logs match the current filters.</td>
                        </tr>
                    </c:when>
                    <c:otherwise>
                        <c:forEach items="${logs}" var="log">
                            <tr>
                                <td class="mono small"><c:out value="${log.createdAt}"/></td>
                                <td><code><c:out value="${log.endpoint}"/></code></td>
                                <td class="mono small"><c:out value="${log.clientKey}"/></td>
                                <td class="mono small"><c:out value="${log.requestMethod}"/></td>
                                <td><rl:statusBadge status="${log.status}"/></td>
                                <td class="mono"><c:out value="${log.httpStatus}"/></td>
                                <td class="mono small">
                                    <c:out value="${log.requestCount}"/>
                                    <c:if test="${not empty log.limitCount}"> / <c:out value="${log.limitCount}"/></c:if>
                                </td>
                                <td class="small"><c:out value="${log.message}"/></td>
                            </tr>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>
                </tbody>
            </table>
        </div>
    </section>
</main>

<script src="${pageContext.request.contextPath}/js/dashboard.js"></script>
</body>
</html>