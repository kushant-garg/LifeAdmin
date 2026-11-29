const apiBaseUrl = (
  import.meta.env.VITE_API_BASE_URL !== undefined
    ? import.meta.env.VITE_API_BASE_URL
    : (import.meta.env.DEV ? "http://localhost:3000" : "")
).replace(/\/+$/, "");

const TOKEN_KEY = "lifeadmin_auth_token";

export function getStoredToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setStoredToken(token) {
  try {
    if (token) {
      localStorage.setItem(TOKEN_KEY, token);
    } else {
      localStorage.removeItem(TOKEN_KEY);
    }
  } catch {
    // Ignore localStorage access restrictions
  }
}

export function clearStoredToken() {
  setStoredToken(null);
}

export async function apiRequest(path, accessToken, options = {}) {
  const token = accessToken || getStoredToken();
  const headers = new Headers(options.headers || {});
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  if (options.body) {
    headers.set("Content-Type", "application/json");
  }

  const response = await fetch(`${apiBaseUrl}${path}`, { ...options, headers });
  if (response.status === 204) return null;

  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    if (response.status === 401) {
      clearStoredToken();
    }
    throw new Error(payload.error || "The request could not be completed.");
  }
  return payload;
}

export async function login(email, password) {
  const data = await apiRequest("/api/auth/signin", null, {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  setStoredToken(data.token);
  return { user: data.user, access_token: data.token };
}

export async function register(email, password) {
  const data = await apiRequest("/api/auth/signup", null, {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  setStoredToken(data.token);
  return { user: data.user, access_token: data.token };
}

export async function getCurrentUser(token) {
  const data = await apiRequest("/api/auth/me", token);
  return data.user;
}
