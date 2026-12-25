<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Admin Login · API Rate-Limiter</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/app.css">
</head>
<body class="login-body">
<main class="login-shell">
    <section class="login-card">
        <div class="login-mark">RL</div>
        <p class="eyebrow">MCA12 · Advanced Java</p>
        <h1>API Rate-Limiter</h1>
        <p class="muted">Real-time traffic monitor · Admin sign in</p>

        <c:if test="${not empty error}">
            <div class="alert alert-error" role="alert">
                <c:out value="${error}"/>
            </div>
        </c:if>

        <form method="post" action="${pageContext.request.contextPath}/login" class="stack">
            <div class="field">
                <label for="username">Username</label>
                <input id="username" name="username" type="text"
                       autocomplete="username" required autofocus
                       value="${fn:escapeXml(username)}">
            </div>
            <div class="field">
                <label for="password">Password</label>
                <input id="password" name="password" type="password"
                       autocomplete="current-password" required>
            </div>
            <button type="submit" class="btn btn-primary btn-block">Sign in</button>
        </form>

        <a class="btn btn-ghost btn-block portal-link" href="${pageContext.request.contextPath}/portal">
            Open User Portal ↗
        </a>
        <p class="hint">Seeded demo account: <code>admin</code> / <code>Admin@123</code></p>
    </section>
</main>
</body>
</html>
