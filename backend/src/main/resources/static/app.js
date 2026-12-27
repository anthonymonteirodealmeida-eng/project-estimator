const loginView = document.getElementById("login-view");
const dashboardView = document.getElementById("dashboard-view");
const loginForm = document.getElementById("login-form");
const loginMessage = document.getElementById("login-message");
const createUserForm = document.getElementById("create-user-form");
const createUserMessage = document.getElementById("create-user-message");
const adminPanel = document.getElementById("admin-panel");
let authorization = null;

function basicAuthorization(username, password) {
    const bytes = new TextEncoder().encode(`${username}:${password}`);
    let binary = "";
    for (const byte of bytes) {
        binary += String.fromCharCode(byte);
    }
    return `Basic ${window.btoa(binary)}`;
}

function setMessage(element, message, isError = false) {
    element.textContent = message;
    element.classList.toggle("is-error", isError);
}

async function responseMessage(response, fallback) {
    try {
        const body = await response.json();
        return body.detail || body.message || fallback;
    } catch {
        return fallback;
    }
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
    loginView.hidden = true;
    dashboardView.hidden = false;
    document.getElementById("profile-username").textContent = profile.username;
    document.getElementById("account-name").textContent = profile.username;
    document.getElementById("account-avatar").textContent = profile.username.slice(0, 1).toUpperCase();
    document.getElementById("account-role").textContent = profile.role;
    adminPanel.hidden = profile.role !== "ADMIN";
    document.getElementById("profile-caption").textContent = profile.role === "ADMIN"
        ? "Você tem acesso administrativo à plataforma."
        : "Sua sessão está autenticada.";
    refreshHealth();
}

loginForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const submit = document.getElementById("login-submit");
    const username = loginForm.elements.username.value.trim();
    const password = loginForm.elements.password.value;
    const candidate = basicAuthorization(username, password);
    submit.disabled = true;
    setMessage(loginMessage, "Verificando acesso...");

    try {
        const response = await fetch("/api/me", {
            headers: { Authorization: candidate },
            cache: "no-store"
        });
        if (!response.ok) {
            throw new Error(response.status === 401
                ? "Usuário ou senha incorretos."
                : await responseMessage(response, "Não foi possível entrar."));
        }
        const profile = await response.json();
        authorization = candidate;
        loginForm.reset();
        setMessage(loginMessage, "");
        showDashboard(profile);
    } catch (error) {
        setMessage(loginMessage, error.message || "Não foi possível conectar à aplicação.", true);
    } finally {
        submit.disabled = false;
    }
});

createUserForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const submit = document.getElementById("create-user-submit");
    const username = createUserForm.elements.username.value.trim();
    const password = createUserForm.elements.password.value;
    const confirmation = createUserForm.elements.confirmPassword.value;
    if (password !== confirmation) {
        setMessage(createUserMessage, "As senhas não conferem.", true);
        return;
    }

    submit.disabled = true;
    setMessage(createUserMessage, "Criando usuário...");
    try {
        const response = await fetch("/api/users", {
            method: "POST",
            headers: {
                Authorization: authorization,
                "Content-Type": "application/json"
            },
            body: JSON.stringify({ username, password })
        });
        if (!response.ok) {
            throw new Error(await responseMessage(response, "Não foi possível criar o usuário."));
        }
        createUserForm.reset();
        setMessage(createUserMessage, `Usuário "${username}" criado com sucesso.`);
    } catch (error) {
        setMessage(createUserMessage, error.message || "Não foi possível conectar à aplicação.", true);
    } finally {
        submit.disabled = false;
    }
});

document.getElementById("refresh-health").addEventListener("click", refreshHealth);

document.getElementById("logout-button").addEventListener("click", () => {
    authorization = null;
    dashboardView.hidden = true;
    adminPanel.hidden = true;
    loginView.hidden = false;
    loginForm.reset();
    createUserForm.reset();
    setMessage(loginMessage, "");
    setMessage(createUserMessage, "");
});
