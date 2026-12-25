(() => {
    "use strict";

    const BASE = document.body.dataset.contextPath || "";
    const STORAGE_KEY = "rateLimiterPortalIdentity";

    const identityPreset = document.getElementById("identityPreset");
    const customIdentity = document.getElementById("customIdentity");
    const identityBadge = document.getElementById("identityBadge");
    const identityNotice = document.getElementById("identityNotice");

    const searchForm = document.getElementById("searchForm");
    const searchQuery = document.getElementById("searchQuery");
    const searchStatus = document.getElementById("searchStatus");
    const searchResults = document.getElementById("searchResults");

    const otpForm = document.getElementById("otpForm");
    const otpDestination = document.getElementById("otpDestination");
    const otpResult = document.getElementById("otpResult");

    const loginForm = document.getElementById("loginForm");
    const loginUsername = document.getElementById("loginUsername");
    const loginPassword = document.getElementById("loginPassword");
    const loginResult = document.getElementById("loginResult");

    const exportBtn = document.getElementById("exportBtn");
    const exportResult = document.getElementById("exportResult");

    const blockTimers = new Map();
    let searchDebounceTimer = null;

    function apiUrl(path) {
        return BASE + path;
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
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) {
            return String(value);
        }
        return date.toLocaleString();
    }

    function readStoredIdentity() {
        try {
            const raw = window.localStorage.getItem(STORAGE_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch (_) {
            return null;
        }
    }

    function storeIdentity(state) {
        try {
            window.localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
        } catch (_) {
            // Local storage is optional for the portal demo.
        }
    }

    function currentIdentity() {
        const preset = identityPreset ? identityPreset.value : "rahul_student";
        if (preset === "ip") {
            return { mode: "ip", key: null, label: "My IP" };
        }
        if (preset === "custom") {
            const value = (customIdentity?.value || "").trim();
            return { mode: "custom", key: value, label: value || "Custom identity" };
        }
        return { mode: "preset", key: preset, label: preset };
    }

    function updateIdentityUI({ announce = false } = {}) {
        const preset = identityPreset?.value || "rahul_student";
        if (customIdentity) {
            customIdentity.hidden = preset !== "custom";
        }

        const identity = currentIdentity();
        if (identityBadge) {
            identityBadge.textContent = identity.label;
        }

        if (announce) {
            if (identity.mode === "custom" && !identity.key) {
                setNotice(identityNotice, "Type a custom identity or choose Use My IP.", "error");
            } else if (identity.mode === "ip") {
                setNotice(identityNotice, "Requests now omit X-API-Key and are tracked by your IP address.", "success");
            } else {
                setNotice(identityNotice, `Requests now use X-API-Key: ${identity.key}`, "success");
            }
        }

        storeIdentity({
            preset,
            custom: customIdentity?.value || ""
        });
    }

    function featureCard(feature) {
        return document.querySelector(`[data-feature="${feature}"]`);
    }

    function clearBlock(feature) {
        const timer = blockTimers.get(feature);
        if (timer) {
            window.clearInterval(timer);
            blockTimers.delete(feature);
        }
        const banner = featureCard(feature)?.querySelector("[data-block-banner]");
        if (!banner) {
            return;
        }
        banner.hidden = true;
        banner.classList.remove("rate-banner-ready");
    }

    function clearAllBlocks() {
        document.querySelectorAll("[data-feature]").forEach((card) => {
            clearBlock(card.dataset.feature);
        });
    }

    function showBlock(feature, reason, retryAfterSeconds) {
        const banner = featureCard(feature)?.querySelector("[data-block-banner]");
        if (!banner) {
            return;
        }

        const reasonElement = banner.querySelector("[data-block-reason]");
        const countdownElement = banner.querySelector("[data-block-countdown]");
        const existingTimer = blockTimers.get(feature);
        if (existingTimer) {
            window.clearInterval(existingTimer);
            blockTimers.delete(feature);
        }

        banner.hidden = false;
        banner.classList.remove("rate-banner-ready");
        if (reasonElement) {
            reasonElement.textContent = reason || "Rate limit exceeded";
        }

        const retryAfter = Math.max(1, Number(retryAfterSeconds) || 1);
        const endsAt = Date.now() + retryAfter * 1000;

        const renderCountdown = () => {
            const remaining = Math.ceil((endsAt - Date.now()) / 1000);
            if (remaining <= 0) {
                if (countdownElement) {
                    countdownElement.textContent = "Ready to retry — send the request again now.";
                }
                banner.classList.add("rate-banner-ready");
                const timer = blockTimers.get(feature);
                if (timer) {
                    window.clearInterval(timer);
                    blockTimers.delete(feature);
                }
                return;
            }
            if (countdownElement) {
                countdownElement.textContent = `Blocked · Try again in ${remaining}s...`;
            }
        };

        renderCountdown();
        const timer = window.setInterval(renderCountdown, 250);
        blockTimers.set(feature, timer);
    }

    function blockInfo(response, payload) {
        const data = payload && typeof payload === "object" ? payload.data : null;
        const retryAfter = (data && data.retryAfterSeconds)
            ?? response.headers.get("Retry-After")
            ?? 1;
        return {
            reason: (payload && payload.message) || `HTTP ${response.status} ${response.statusText || ""}`.trim(),
            retryAfterSeconds: Number(retryAfter) || 1
        };
    }

    async function portalFetch(path, options = {}) {
        const identity = currentIdentity();
        if (identity.mode === "custom" && !identity.key) {
            throw new Error("Type a custom identity or choose Use My IP.");
        }

        const headers = {
            Accept: "application/json",
            ...(options.headers || {})
        };
        if (identity.key) {
            headers["X-API-Key"] = identity.key;
        }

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

    function renderFeatureError(container, message) {
        if (!container) {
            return;
        }
        const card = document.createElement("div");
        card.className = "result-card result-card-error";
        const text = document.createElement("p");
        text.className = "small";
        text.textContent = message;
        card.appendChild(text);
        container.replaceChildren(card);
    }

    function createResultCard({ badge, badgeVariant = "idle", endpoint, title, lines = [], chips = [], className = "" }) {
        const card = document.createElement("article");
        card.className = `result-card ${className}`.trim();

        const head = document.createElement("div");
        head.className = "result-card-head";
        if (badge) {
            const badgeElement = document.createElement("span");
            badgeElement.className = `badge badge-${badgeVariant}`;
            badgeElement.textContent = badge;
            head.appendChild(badgeElement);
        }
        if (endpoint) {
            const code = document.createElement("code");
            code.textContent = endpoint;
            head.appendChild(code);
        }
        card.appendChild(head);

        if (title) {
            const heading = document.createElement("h3");
            heading.textContent = title;
            card.appendChild(heading);
        }

        lines.forEach((line) => {
            const text = document.createElement("p");
            text.className = "small muted";
            text.textContent = line;
            card.appendChild(text);
        });

        if (chips.length > 0) {
            const chipList = document.createElement("div");
            chipList.className = "chip-list result-chips";
            chips.forEach((chipValue) => {
                const chip = document.createElement("span");
                chip.className = "chip mono";
                chip.textContent = chipValue;
                chipList.appendChild(chip);
            });
            card.appendChild(chipList);
        }

        return card;
    }

    function renderSearchResults(results, message) {
        if (!searchResults) {
            return;
        }
        if (searchStatus) {
            searchStatus.textContent = message || `${results.length} result(s)`;
        }

        searchResults.replaceChildren();
        if (results.length === 0) {
            const empty = document.createElement("p");
            empty.className = "muted small";
            empty.textContent = "No matching courses found. Try Java, Spring, AOP, or JDBC.";
            searchResults.appendChild(empty);
            return;
        }

        const fragment = document.createDocumentFragment();
        results.forEach((item) => {
            const card = document.createElement("article");
            card.className = "result-card search-result-card";

            const head = document.createElement("div");
            head.className = "result-card-head";

            const category = document.createElement("span");
            category.className = "badge badge-idle";
            category.textContent = item.category || "Course";

            const endpoint = document.createElement("code");
            endpoint.textContent = item.endpoint || "/api/search";

            head.append(category, endpoint);

            const title = document.createElement("h3");
            title.textContent = item.title || "Untitled result";

            const meta = document.createElement("p");
            meta.className = "small muted";
            meta.textContent = `Result ID: ${item.id || "n/a"}`;

            card.append(head, title, meta);
            fragment.appendChild(card);
        });
        searchResults.appendChild(fragment);
    }

    async function runSearch(query) {
        const trimmed = (query || "").trim();
        if (searchStatus) {
            searchStatus.textContent = trimmed
                ? `Searching for "${trimmed}"…`
                : "Loading sample results…";
        }

        try {
            const params = new URLSearchParams();
            if (trimmed) {
                params.set("q", trimmed);
            }
            const suffix = params.toString() ? `?${params.toString()}` : "";
            const { response, payload } = await portalFetch(`/api/search${suffix}`);

            if (response.status === 429) {
                const info = blockInfo(response, payload);
                showBlock("search", info.reason, info.retryAfterSeconds);
                if (searchStatus) {
                    searchStatus.textContent = `Request blocked. ${info.reason}`;
                }
                return;
            }
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }

            clearBlock("search");
            const results = payload && Array.isArray(payload.data) ? payload.data : [];
            renderSearchResults(results, payload?.message || `${results.length} result(s)`);
        } catch (error) {
            if (searchStatus) {
                searchStatus.textContent = error instanceof Error ? error.message : "Search failed";
            }
        }
    }

    async function submitOtp(destination) {
        try {
            const { response, payload } = await portalFetch("/api/otp", {
                method: "POST",
                body: { destination }
            });

            if (response.status === 429) {
                const info = blockInfo(response, payload);
                showBlock("otp", info.reason, info.retryAfterSeconds);
                renderFeatureError(otpResult, `OTP request blocked. ${info.reason}`);
                return;
            }
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }

            clearBlock("otp");
            const data = payload?.data || {};
            const expiresInMinutes = Math.max(1, Math.round((Number(data.expiresInSeconds) || 300) / 60));
            otpResult.replaceChildren(createResultCard({
                badge: "OTP SENT",
                badgeVariant: "allowed",
                endpoint: "POST /api/otp",
                title: payload?.message || "Simulated OTP dispatch completed",
                lines: [
                    `Masked destination: ${data.destination || destination}`,
                    `Expires in ${expiresInMinutes} minute(s)`
                ],
                className: "result-card-success"
            }));
        } catch (error) {
            renderFeatureError(otpResult, error instanceof Error ? error.message : "OTP request failed");
        }
    }

    async function submitLogin(username, password) {
        try {
            const { response, payload } = await portalFetch("/api/login", {
                method: "POST",
                body: { username, password }
            });

            if (response.status === 429) {
                const info = blockInfo(response, payload);
                showBlock("login", info.reason, info.retryAfterSeconds);
                renderFeatureError(loginResult, `Login attempt blocked. ${info.reason}`);
                return;
            }
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }

            clearBlock("login");
            const data = payload?.data || {};
            const authenticated = Boolean(data.authenticated);
            loginResult.replaceChildren(createResultCard({
                badge: authenticated ? "AUTHENTICATED" : "CHECK CREDENTIALS",
                badgeVariant: authenticated ? "allowed" : "idle",
                endpoint: "POST /api/login",
                title: data.message || payload?.message || "Login check completed",
                lines: [
                    `Username: ${data.username || username || "guest"}`,
                    `Simulated status: ${data.status || "UNKNOWN"}`
                ],
                className: authenticated ? "result-card-success" : ""
            }));
        } catch (error) {
            renderFeatureError(loginResult, error instanceof Error ? error.message : "Login request failed");
        }
    }

    async function generateReport() {
        if (!exportBtn) {
            return;
        }
        exportBtn.disabled = true;
        try {
            const { response, payload } = await portalFetch("/api/export");

            if (response.status === 429) {
                const info = blockInfo(response, payload);
                showBlock("export", info.reason, info.retryAfterSeconds);
                renderFeatureError(exportResult, `Report generation blocked. ${info.reason}`);
                return;
            }
            if (!response.ok) {
                throw new Error((payload && payload.message) || `HTTP ${response.status}`);
            }

            clearBlock("export");
            const data = payload?.data || {};
            const endpoints = Array.isArray(data.endpointsCovered) ? data.endpointsCovered : [];
            exportResult.replaceChildren(createResultCard({
                badge: data.status || "READY",
                badgeVariant: "allowed",
                endpoint: "GET /api/export",
                title: `Report ${data.reportId || ""}`.trim(),
                lines: [
                    `Generated: ${formatTimestamp(data.generatedAt)}`,
                    `Format: ${data.format || "JSON summary"}`,
                    `Simulated records: ${data.simulatedRecords ?? 0}`
                ],
                chips: endpoints,
                className: "result-card-success"
            }));
        } catch (error) {
            renderFeatureError(exportResult, error instanceof Error ? error.message : "Report generation failed");
        } finally {
            exportBtn.disabled = false;
        }
    }

    identityPreset?.addEventListener("change", () => {
        clearAllBlocks();
        updateIdentityUI({ announce: true });
    });

    customIdentity?.addEventListener("input", () => {
        clearAllBlocks();
        updateIdentityUI();
    });

    customIdentity?.addEventListener("blur", () => {
        updateIdentityUI({ announce: true });
    });

    searchForm?.addEventListener("submit", (event) => {
        event.preventDefault();
        window.clearTimeout(searchDebounceTimer);
        runSearch(searchQuery?.value || "");
    });

    searchQuery?.addEventListener("input", () => {
        window.clearTimeout(searchDebounceTimer);
        const value = searchQuery.value.trim();
        if (value.length >= 2) {
            searchDebounceTimer = window.setTimeout(() => runSearch(value), 450);
        }
    });

    document.querySelectorAll("[data-search-chip]").forEach((button) => {
        button.addEventListener("click", () => {
            const value = button.dataset.searchChip || "";
            if (searchQuery) {
                searchQuery.value = value;
            }
            window.clearTimeout(searchDebounceTimer);
            runSearch(value);
        });
    });

    otpForm?.addEventListener("submit", (event) => {
        event.preventDefault();
        const destination = (otpDestination?.value || "").trim();
        if (!destination) {
            otpDestination?.focus();
            return;
        }
        submitOtp(destination);
    });

    loginForm?.addEventListener("submit", (event) => {
        event.preventDefault();
        submitLogin(
            (loginUsername?.value || "").trim(),
            loginPassword?.value || ""
        );
    });

    exportBtn?.addEventListener("click", generateReport);

    const storedIdentity = readStoredIdentity();
    if (storedIdentity && identityPreset) {
        const allowedPresets = ["rahul_student", "priya_guest", "custom", "ip"];
        if (allowedPresets.includes(storedIdentity.preset)) {
            identityPreset.value = storedIdentity.preset;
        }
        if (customIdentity && storedIdentity.custom) {
            customIdentity.value = storedIdentity.custom;
        }
    }
    updateIdentityUI();
})();
