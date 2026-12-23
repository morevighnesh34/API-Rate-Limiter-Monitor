(() => {
    "use strict";

    const BASE = document.body.dataset.contextPath || "";

    const DEMO_CALLS = {
        login: {
            method: "POST",
            url: "/api/login",
            body: { username: "student", password: "demo-password" }
        },
        otp: {
            method: "POST",
            url: "/api/otp",
            body: { destination: "student@example.com" }
        },
        search: {
            method: "GET",
            url: "/api/search?q=spring"
        },
        export: {
            method: "GET",
            url: "/api/export"
        }
    };

    const HTTP_LABELS = {
        200: "200 OK",
        429: "429 Too Many Requests"
    };

    const demoClientKey = document.getElementById("demoClientKey");
    const demoHttpBadge = document.getElementById("demoHttpBadge");
    const demoEndpoint = document.getElementById("demoEndpoint");
    const demoMessage = document.getElementById("demoMessage");
    const demoRemaining = document.getElementById("demoRemaining");
    const demoRetry = document.getElementById("demoRetry");
    const demoHistory = document.getElementById("demoHistory");

    const rulesTableBody = document.getElementById("rulesTableBody");
    const ruleNotice = document.getElementById("ruleNotice");

    const clientControlKey = document.getElementById("clientControlKey");
    const clientNotice = document.getElementById("clientNotice");

    const statusFilter = document.getElementById("statusFilter");
    const endpointFilter = document.getElementById("endpointFilter");
    const logsTableBody = document.getElementById("logsTableBody");
    const logsNotice = document.getElementById("logsNotice");

    function apiUrl(path) {
        return BASE + path;
    }

    async function apiFetch(path, options = {}) {
        const headers = {
            Accept: "application/json",
            ...(options.headers || {})
        };
        const config = {
            method: options.method || "GET",
            headers,
            credentials: "same-origin"
        };

        if (options.body !== undefined) {
            headers["Content-Type"] = "application/json";
            config.body = JSON.stringify(options.body);
        }

        const response = await fetch(apiUrl(path), config);
        let payload = null;
        try {
            payload = await response.json();
        } catch (_) {
            payload = null;
        }
        return { response, payload };
    }

    function setNotice(element, message, tone = "") {
        if (!element) {
            return;
        }
        element.textContent = message;
        element.className = tone ? `notice notice-${tone}` : "notice";
        window.clearTimeout(element._noticeTimer);
        if (message && tone !== "error") {
            element._noticeTimer = window.setTimeout(() => {
                if (element.textContent === message) {
                    element.textContent = "";
                    element.className = "notice";
                }
            }, 4500);
        }
    }

    function statusLabel(code, fallbackText) {
        if (HTTP_LABELS[code]) {
            return HTTP_LABELS[code];
        }
        return `${code} ${fallbackText || ""}`.trim();
    }

    function formatTimestamp(value) {
        if (!value) {
            return "—";
        }
        return String(value).replace("T", " ").replace(/\.\d+$/, "");
    }

    function updateSummary(kind) {
        const total = document.querySelector('[data-summary="total"]');
        const allowed = document.querySelector('[data-summary="allowed"]');
        const blocked = document.querySelector('[data-summary="blocked"]');
        if (total) {
            total.textContent = String((Number(total.textContent) || 0) + 1);
        }
        if (kind === "allowed" && allowed) {
            allowed.textContent = String((Number(allowed.textContent) || 0) + 1);
        }
        if (kind === "blocked" && blocked) {
            blocked.textContent = String((Number(blocked.textContent) || 0) + 1);
        }
    }

    function resetTrafficSummary() {
        ["total", "allowed", "blocked"].forEach((key) => {
            const element = document.querySelector(`[data-summary="${key}"]`);
            if (element) {
                element.textContent = "0";
            }
        });
    }

    function setBadge(element, label, variant) {
        if (!element) {
            return;
        }
        element.className = `badge badge-${variant}`;
        element.textContent = label;
    }

    function resolveRemainingText(response, data) {
        const whitelisted = response.headers.get("X-RateLimit-Whitelisted") === "true";
        const disabled = response.headers.get("X-RateLimit-Enabled") === "false";
        const limitHeader = response.headers.get("X-RateLimit-Limit");
        const remainingHeader = response.headers.get("X-RateLimit-Remaining");
        const limit = data && data.limit !== undefined ? data.limit : limitHeader;

        if (whitelisted) {
            return `Whitelisted (${limit !== null ? limit : "unlimited"})`;
        }
        if (disabled) {
            return "Rate limiting disabled";
        }
        if (remainingHeader !== null && limit !== null) {
            return `${remainingHeader} / ${limit}`;
        }
        if (data && data.remaining !== undefined && limit !== null) {
            return `${data.remaining} / ${limit}`;
        }
        return "n/a";
    }

    function addDemoHistory(entry) {
        if (!demoHistory) {
            return;
        }
        const item = document.createElement("li");

        const time = document.createElement("span");
        time.className = "mono small muted";
        time.textContent = new Date().toLocaleTimeString();

        const endpoint = document.createElement("code");
        endpoint.textContent = entry.endpoint;

        const badge = document.createElement("span");
        badge.className = `badge badge-${entry.variant}`;
        badge.textContent = entry.label;

        const meta = document.createElement("span");
        meta.className = "small muted";
        meta.textContent = entry.retryAfter
            ? `remaining ${entry.remaining}; retry after ${entry.retryAfter}s`
            : `remaining ${entry.remaining}`;

        item.append(time, endpoint, badge, meta);
        demoHistory.prepend(item);
        while (demoHistory.children.length > 6) {
            demoHistory.lastElementChild.remove();
        }
    }

    async function runDemo(action) {
        const definition = DEMO_CALLS[action];
        if (!definition) {
            return;
        }

        const clientKey = (demoClientKey?.value || "").trim();
        if (!clientKey) {
            setBadge(demoHttpBadge, "CLIENT KEY REQUIRED", "error");
            demoMessage.textContent = "Enter an X-API-Key before running a demo request.";
            demoRemaining.textContent = "Remaining: —";
            demoRetry.textContent = "Retry-After: —";
            demoClientKey?.focus();
            return;
        }

        const endpointLabel = `${definition.method} ${definition.url}`;
        let response;
        let payload;

        try {
            const result = await apiFetch(definition.url, {
                method: definition.method,
                body: definition.body,
                headers: { "X-API-Key": clientKey }
            });
            response = result.response;
            payload = result.payload;
        } catch (error) {
            setBadge(demoHttpBadge, "NETWORK ERROR", "error");
            demoEndpoint.textContent = endpointLabel;
            demoMessage.textContent = error instanceof Error ? error.message : "Request failed";
            demoRemaining.textContent = "Remaining: —";
            demoRetry.textContent = "Retry-After: —";
            return;
        }

        const code = response.status;
        const data = payload && typeof payload === "object" ? payload.data : null;
        const variant = response.ok ? "allowed" : (code === 429 ? "blocked" : "error");
        const label = statusLabel(code, response.statusText);
        const remainingText = resolveRemainingText(response, data);
        const retryAfter = (data && data.retryAfterSeconds) || response.headers.get("Retry-After");
        const windowSeconds = (data && data.windowSeconds) || response.headers.get("X-RateLimit-Window");

        setBadge(demoHttpBadge, label, variant);
        demoEndpoint.textContent = endpointLabel;
        demoMessage.textContent = (payload && payload.message)
            || (response.ok ? "Request completed" : label);
        demoRemaining.textContent = `Remaining: ${remainingText}`;
        demoRetry.textContent = retryAfter
            ? `Retry-After: ${retryAfter}s`
            : (windowSeconds ? `Window: ${windowSeconds}s` : "Retry-After: —");

        addDemoHistory({
            endpoint: endpointLabel,
            label,
            variant,
            remaining: remainingText,
            retryAfter
        });

        updateSummary(response.ok ? "allowed" : (code === 429 ? "blocked" : "none"));

        await Promise.allSettled([
            loadLogs({ silent: true }),
            loadClientStatus()
        ]);
    }

    function renderChipSet(containerId, countId, values, extraClass) {
        const container = document.getElementById(containerId);
        const count = document.getElementById(countId);
        const items = Array.isArray(values) ? [...values].sort() : [];

        if (count) {
            count.textContent = String(items.length);
        }
        if (!container) {
            return;
        }

        container.replaceChildren();
        if (items.length === 0) {
            const empty = document.createElement("span");
            empty.className = "muted small";
            empty.textContent = "None";
            container.appendChild(empty);
            return;
        }

        items.forEach((value) => {
            const chip = document.createElement("span");
            chip.className = `chip mono ${extraClass}`.trim();
            chip.textContent = value;
            container.appendChild(chip);
        });
    }

    function renderClientStatus(status) {
        if (!status) {
            return;
        }

        const tracked = Array.isArray(status.trackedKeys) ? status.trackedKeys : [];
        const activeSummary = document.querySelector('[data-summary="activeClients"]');
        if (activeSummary) {
            activeSummary.textContent = String(tracked.length);
        }

        renderChipSet("trackedClients", "trackedCount", tracked, "");
        renderChipSet("blockedClients", "blockedCount", status.blockedKeys, "chip-blocked");
        renderChipSet("whitelistedClients", "whitelistedCount", status.whitelistedKeys, "chip-allowed");
    }

    async function loadClientStatus() {
        try {
            const { response, payload } = await apiFetch("/api/admin/clients/status");
            if (response.ok && payload && payload.data) {
                renderClientStatus(payload.data);
            }
        } catch (_) {
            // Keep the last rendered status when a background refresh fails.
        }
    }

    async function updateClient(action) {
        const clientKey = (clientControlKey?.value || "").trim();
        if (!clientKey) {
            setNotice(clientNotice, "Enter a client key first.", "error");
            clientControlKey?.focus();
            return;
        }

        const settings = {
            reset: { method: "POST", path: "/api/admin/clients/reset", label: "Reset / unblocked" },
            whitelist: { method: "POST", path: "/api/admin/clients/whitelist", label: "Whitelisted" },
            unwhitelist: { method: "DELETE", path: "/api/admin/clients/whitelist", label: "Removed from whitelist" }
        }[action];

        if (!settings) {
            return;
        }

        try {
            const { response, payload } = await apiFetch(settings.path, {
                method: settings.method,
                body: { clientKey }
            });
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }
            if (payload && payload.data) {
                renderClientStatus(payload.data);
            } else {
                await loadClientStatus();
            }
            setNotice(clientNotice, `${settings.label}: ${clientKey}`, "success");
        } catch (error) {
            setNotice(clientNotice, error instanceof Error ? error.message : "Client update failed", "error");
        }
    }

    async function saveRule(button) {
        const row = button.closest("[data-rule-row]");
        if (!row) {
            return;
        }

        const ruleId = row.dataset.ruleId;
        const endpoint = row.querySelector("code")?.textContent?.trim() || "rule";
        const maxRequests = Number(row.querySelector(".rule-limit")?.value);
        const windowSeconds = Number(row.querySelector(".rule-window")?.value);
        const enabled = Boolean(row.querySelector(".rule-enabled")?.checked);

        if (!Number.isInteger(maxRequests) || maxRequests < 1
            || !Number.isInteger(windowSeconds) || windowSeconds < 1) {
            setNotice(ruleNotice, "Enter positive whole numbers for max requests and window.", "error");
            return;
        }

        button.disabled = true;
        try {
            const { response, payload } = await apiFetch(`/api/admin/rules/${encodeURIComponent(ruleId)}`, {
                method: "PUT",
                body: { maxRequests, windowSeconds, enabled }
            });
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }
            setNotice(
                ruleNotice,
                `Saved ${endpoint}: ${maxRequests} req / ${windowSeconds}s${enabled ? "" : " (disabled)"}.`,
                "success"
            );
            row.classList.add("row-saved");
            window.setTimeout(() => row.classList.remove("row-saved"), 1200);
        } catch (error) {
            setNotice(ruleNotice, error instanceof Error ? error.message : "Rule update failed", "error");
        } finally {
            button.disabled = false;
        }
    }

    function textCell(text, className) {
        const cell = document.createElement("td");
        if (className) {
            cell.className = className;
        }
        cell.textContent = text === null || text === undefined ? "" : String(text);
        return cell;
    }

    function codeCell(text) {
        const cell = document.createElement("td");
        const code = document.createElement("code");
        code.textContent = text === null || text === undefined ? "" : String(text);
        cell.appendChild(code);
        return cell;
    }

    function statusCell(status) {
        const normalized = String(status || "UNKNOWN").trim().toUpperCase();
        const isKnown = normalized === "ALLOWED" || normalized === "BLOCKED";
        const variant = normalized === "ALLOWED" ? "allowed" : (normalized === "BLOCKED" ? "blocked" : "unknown");

        const cell = document.createElement("td");
        const badge = document.createElement("span");
        badge.className = `badge badge-${variant}`;
        badge.textContent = isKnown ? normalized : "UNKNOWN";
        cell.appendChild(badge);
        return cell;
    }

    function renderLogs(logs) {
        if (!logsTableBody) {
            return;
        }

        logsTableBody.replaceChildren();

        if (!Array.isArray(logs) || logs.length === 0) {
            const row = document.createElement("tr");
            const cell = document.createElement("td");
            cell.colSpan = 8;
            cell.className = "empty-cell";
            cell.textContent = "No traffic logs match the current filters.";
            row.appendChild(cell);
            logsTableBody.appendChild(row);
            return;
        }

        const fragment = document.createDocumentFragment();
        logs.forEach((log) => {
            const row = document.createElement("tr");
            const countText = log.limitCount !== null && log.limitCount !== undefined
                ? `${log.requestCount ?? 0} / ${log.limitCount}`
                : `${log.requestCount ?? 0}`;

            row.append(
                textCell(formatTimestamp(log.createdAt), "mono small"),
                codeCell(log.endpoint),
                textCell(log.clientKey, "mono small"),
                textCell(log.requestMethod, "mono small"),
                statusCell(log.status),
                textCell(log.httpStatus, "mono"),
                textCell(countText, "mono small"),
                textCell(log.message, "small")
            );
            fragment.appendChild(row);
        });
        logsTableBody.appendChild(fragment);
    }

    async function loadLogs({ silent = false } = {}) {
        const params = new URLSearchParams({ limit: "100" });
        if (statusFilter && statusFilter.value !== "ALL") {
            params.set("status", statusFilter.value);
        }
        if (endpointFilter && endpointFilter.value !== "ALL") {
            params.set("endpoint", endpointFilter.value);
        }

        try {
            const { response, payload } = await apiFetch(`/api/admin/logs?${params.toString()}`);
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }
            const data = payload && payload.data ? payload.data : {};
            renderLogs(data.logs || []);
            if (!silent) {
                setNotice(logsNotice, `Loaded ${data.totalCount ?? 0} matching log(s).`, "success");
            }
        } catch (error) {
            if (!silent) {
                setNotice(logsNotice, error instanceof Error ? error.message : "Could not load logs", "error");
            }
        }
    }

    async function clearLogs() {
        if (!window.confirm("Clear all traffic logs from MySQL?")) {
            return;
        }

        try {
            const { response, payload } = await apiFetch("/api/admin/logs", { method: "DELETE" });
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }
            renderLogs([]);
            resetTrafficSummary();
            const clearedCount = payload && payload.data ? payload.data.clearedCount : 0;
            setNotice(logsNotice, `Cleared ${clearedCount ?? 0} traffic log(s).`, "success");
        } catch (error) {
            setNotice(logsNotice, error instanceof Error ? error.message : "Could not clear logs", "error");
        }
    }

    document.querySelectorAll("[data-demo-action]").forEach((button) => {
        button.addEventListener("click", () => runDemo(button.dataset.demoAction));
    });

    rulesTableBody?.addEventListener("click", (event) => {
        const button = event.target.closest(".save-rule-btn");
        if (button) {
            saveRule(button);
        }
    });

    document.getElementById("resetClientBtn")?.addEventListener("click", () => updateClient("reset"));
    document.getElementById("whitelistClientBtn")?.addEventListener("click", () => updateClient("whitelist"));
    document.getElementById("unwhitelistClientBtn")?.addEventListener("click", () => updateClient("unwhitelist"));

    statusFilter?.addEventListener("change", () => loadLogs());
    endpointFilter?.addEventListener("change", () => loadLogs());
    document.getElementById("refreshLogsBtn")?.addEventListener("click", () => loadLogs());
    document.getElementById("clearLogsBtn")?.addEventListener("click", clearLogs);

    window.setInterval(() => {
        if (!document.hidden) {
            loadLogs({ silent: true });
        }
    }, 5000);

    window.setInterval(() => {
        if (!document.hidden) {
            loadClientStatus();
        }
    }, 10000);
})();