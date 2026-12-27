const portalUrl = "https://anthonyengsoft.com.br/login.php";
const tokenStorageKey = "project-estimator-access-token";
const dashboardView = document.getElementById("dashboard-view");
const authStatus = document.getElementById("auth-status");
let accessToken = "";

async function responseMessage(response, fallback) {
    try {
        const body = await response.json();
        return body.detail || body.message || fallback;
    } catch {
        return fallback;
    }
}

function returnToPortal() {
    sessionStorage.removeItem(tokenStorageKey);
    window.location.replace(portalUrl);
}

async function authenticatedFetch(url, options = {}) {
    const headers = new Headers(options.headers || {});
    headers.set("Authorization", `Bearer ${accessToken}`);
    const response = await fetch(url, { ...options, headers, cache: "no-store" });
    if (response.status === 401) {
        returnToPortal();
    }
    return response;
}

async function refreshHealth() {
    const dot = document.getElementById("health-dot");
    const status = document.getElementById("health-status");
    const detail = document.getElementById("health-detail");
    const updated = document.getElementById("health-updated");
    dot.className = "health-dot is-loading";
    status.textContent = "Verificando...";
    detail.textContent = "Conferindo conexão com a API.";

    try {
        const response = await fetch("/api/health", { cache: "no-store" });
        if (!response.ok) {
            throw new Error("A API respondeu com erro.");
        }
        const body = await response.json();
        dot.className = "health-dot";
        status.textContent = body.status === "UP" ? "Operacional" : "Indisponível";
        detail.textContent = body.status === "UP" ? "Serviços respondendo normalmente." : "A API informou uma condição inesperada.";
    } catch {
        dot.className = "health-dot is-error";
        status.textContent = "Indisponível";
        detail.textContent = "Não foi possível conectar à API.";
    }
    updated.textContent = `Última verificação: ${new Intl.DateTimeFormat("pt-BR", { timeStyle: "short" }).format(new Date())}`;
}

function showDashboard(profile) {
    authStatus.hidden = true;
    dashboardView.hidden = false;
    document.getElementById("profile-username").textContent = profile.username;
    document.getElementById("account-name").textContent = profile.username;
    document.getElementById("account-avatar").textContent = profile.username.slice(0, 1).toUpperCase();
    document.getElementById("account-role").textContent = profile.role;
    document.getElementById("profile-caption").textContent = profile.role === "ADMIN"
        ? "Você tem acesso administrativo à plataforma."
        : "Sua sessão está autenticada.";
    refreshHealth();
}

async function startSession() {
    const ticket = new URLSearchParams(window.location.hash.slice(1)).get("ticket");
    if (ticket) {
        history.replaceState(null, "", "/");
        const response = await fetch("/api/sso/exchange", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ ticket }),
            cache: "no-store"
        });
        if (!response.ok) {
            throw new Error(await responseMessage(response, "O acesso expirou. Abra o Project Estimator pelo painel do site."));
        }
        const body = await response.json();
        accessToken = body.token;
        sessionStorage.setItem(tokenStorageKey, accessToken);
    } else {
        accessToken = sessionStorage.getItem(tokenStorageKey) || "";
    }

    if (!accessToken) {
        returnToPortal();
        return;
    }

    const response = await authenticatedFetch("/api/me");
    if (!response.ok) {
        throw new Error(await responseMessage(response, "Não foi possível validar seu acesso."));
    }
    showDashboard(await response.json());
}

document.getElementById("refresh-health").addEventListener("click", refreshHealth);

document.getElementById("logout-button").addEventListener("click", () => {
    sessionStorage.removeItem(tokenStorageKey);
    accessToken = "";
    window.location.replace("https://anthonyengsoft.com.br/");
});

startSession().catch((error) => {
    authStatus.textContent = error.message || "Não foi possível validar seu acesso.";
    authStatus.classList.add("is-error");
    sessionStorage.removeItem(tokenStorageKey);
});
