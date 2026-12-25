(() => {
    "use strict";

    const BASE = document.body.dataset.contextPath || "";
    const REFRESH_INTERVAL_MS = 1500;

    const rulesTableBody = document.getElementById("rulesTableBody");
    const ruleNotice = document.getElementById("ruleNotice");
    const clientControlKey = document.getElementById("clientControlKey");
    const clientNotice = document.getElementById("clientNotice");
    const blockedClients = document.getElementById("blockedClients");
    const statusFilter = document.getElementById("statusFilter");
    const endpointFilter = document.getElementById("endpointFilter");
    const logsTableBody = document.getElementById("logsTableBody");
    const logsNotice = document.getElementById("logsNotice");
    const liveSyncedAt = document.getElementById("liveSyncedAt");

    let liveRefreshInFlight = false;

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
            credentials: "same-origin",
            cache: "no-store"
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

    function formatTimestamp(value) {
        if (!value) {
            return "—";
        }
        return String(value).replace("T", " ").replace(/\.\d+$/, "");
    }

    function formatClock() {
        return new Date().toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit",
            second: "2-digit"
        });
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

    function renderSummary(summary) {
        const values = {
            total: summary.totalRequests,
            allowed: summary.allowedCount,
            blocked: summary.blockedCount,
            activeClients: summary.activeTrackedClients
        };

        Object.entries(values).forEach(([key, value]) => {
            const element = document.querySelector(`[data-summary="${key}"]`);
            if (element) {
                element.textContent = String(value ?? 0);
            }
        });
    }

    function renderChipSet(containerId, countId, values, extraClass, { unblockable = false } = {}) {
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

            const label = document.createElement("span");
            label.textContent = value;
            chip.appendChild(label);

            if (unblockable) {
                const button = document.createElement("button");
                button.type = "button";
                button.className = "chip-action";
                button.dataset.unblockKey = value;
                button.setAttribute("aria-label", `Unblock ${value}`);
                button.textContent = "Unblock";
                chip.appendChild(button);
            }

            container.appendChild(chip);
        });
    }

    function renderClientStatus(status) {
        if (!status) {
            return;
        }

        const tracked = Array.isArray(status.trackedKeys) ? status.trackedKeys : [];
        renderChipSet("trackedClients", "trackedCount", tracked, "");
        renderChipSet("blockedClients", "blockedCount", status.blockedKeys, "chip-blocked", { unblockable: true });
        renderChipSet("whitelistedClients", "whitelistedCount", status.whitelistedKeys, "chip-allowed");
    }

    function renderDashboardLive(data) {
        if (!data) {
            return;
        }

        renderSummary(data);
        renderClientStatus(data);
        const logs = data.logs && Array.isArray(data.logs.logs) ? data.logs.logs : [];
        renderLogs(logs);
        if (liveSyncedAt) {
            liveSyncedAt.textContent = `· ${formatClock()}`;
        }
    }

    async function refreshDashboardLive({ silent = false } = {}) {
        if (liveRefreshInFlight) {
            return;
        }
        liveRefreshInFlight = true;

        const params = new URLSearchParams({ limit: "100" });
        if (statusFilter && statusFilter.value !== "ALL") {
            params.set("status", statusFilter.value);
        }
        if (endpointFilter && endpointFilter.value !== "ALL") {
            params.set("endpoint", endpointFilter.value);
        }

        try {
            const { response, payload } = await apiFetch(`/api/admin/dashboard/live?${params.toString()}`);
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }
            renderDashboardLive(payload && payload.data);
            if (!silent) {
                setNotice(logsNotice, "Live dashboard refreshed.", "success");
            }
        } catch (error) {
            if (!silent) {
                setNotice(logsNotice, error instanceof Error ? error.message : "Could not refresh dashboard", "error");
            }
        } finally {
            liveRefreshInFlight = false;
        }
    }

    async function updateClient(action, explicitKey = "") {
        const clientKey = (explicitKey || clientControlKey?.value || "").trim();
        if (!clientKey) {
            setNotice(clientNotice, "Enter a client key first.", "error");
            clientControlKey?.focus();
            return;
        }
        if (clientControlKey) {
            clientControlKey.value = clientKey;
        }

        const settings = {
            reset: { method: "POST", path: "/api/admin/clients/reset", label: "Unblocked" },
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
            }
            await refreshDashboardLive({ silent: true });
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
            await refreshDashboardLive({ silent: true });
        } catch (error) {
            setNotice(ruleNotice, error instanceof Error ? error.message : "Rule update failed", "error");
        } finally {
            button.disabled = false;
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
            await refreshDashboardLive({ silent: true });
            const clearedCount = payload && payload.data ? payload.data.clearedCount : 0;
            setNotice(logsNotice, `Cleared ${clearedCount ?? 0} traffic log(s).`, "success");
        } catch (error) {
            setNotice(logsNotice, error instanceof Error ? error.message : "Could not clear logs", "error");
        }
    }

    rulesTableBody?.addEventListener("click", (event) => {
        const button = event.target.closest(".save-rule-btn");
        if (button) {
            saveRule(button);
        }
    });

    blockedClients?.addEventListener("click", (event) => {
        const button = event.target.closest("[data-unblock-key]");
        if (button) {
            updateClient("reset", button.dataset.unblockKey || "");
        }
    });

    document.getElementById("resetClientBtn")?.addEventListener("click", () => updateClient("reset"));
    document.getElementById("whitelistClientBtn")?.addEventListener("click", () => updateClient("whitelist"));
    document.getElementById("unwhitelistClientBtn")?.addEventListener("click", () => updateClient("unwhitelist"));

    statusFilter?.addEventListener("change", () => refreshDashboardLive());
    endpointFilter?.addEventListener("change", () => refreshDashboardLive());
    document.getElementById("refreshLogsBtn")?.addEventListener("click", () => refreshDashboardLive());
    document.getElementById("clearLogsBtn")?.addEventListener("click", clearLogs);

    document.addEventListener("visibilitychange", () => {
        if (!document.hidden) {
            refreshDashboardLive({ silent: true });
        }
    });

    refreshDashboardLive({ silent: true });
    window.setInterval(() => {
        if (!document.hidden) {
            refreshDashboardLive({ silent: true });
        }
    }, REFRESH_INTERVAL_MS);
})();
