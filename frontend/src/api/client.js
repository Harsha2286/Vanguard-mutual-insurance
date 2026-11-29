const DEFAULT_GATEWAY = '';

export const API_URL = import.meta.env.VITE_API_URL || DEFAULT_GATEWAY;
export const DISPLAY_API_URL = import.meta.env.VITE_API_URL || (import.meta.env.DEV ? 'http://localhost:8080' : window.location.origin);

let onUnauthorized = null;

export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

export function decodeJwtPayload(token) {
  if (!token || typeof token !== 'string') return null;
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    return JSON.parse(atob(padded));
  } catch {
    return null;
  }
}

export async function apiRequest(path, { method = 'GET', body, token, signal } = {}) {
  const headers = {
    'Content-Type': 'application/json',
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(`${API_URL}${path}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal,
    });
  } catch (networkError) {
    if (networkError.name === 'AbortError') throw networkError;
    const err = new Error('Cannot reach API Gateway (localhost:8080). Make sure the backend services are running.');
    err.isNetworkError = true;
    throw err;
  }

  const text = await response.text();
  let payload = null;
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      payload = { message: text };
    }
  }

  if (response.status === 401 && !path.startsWith('/auth/')) {
    if (onUnauthorized) onUnauthorized();
    throw new Error('Your session has expired. Please sign in again.');
  }

  if (!response.ok || payload?.status === 'error') {
    const err = new Error(payload?.message || `Request failed (${response.status})`);
    err.status = response.status;
    err.payload = payload;
    throw err;
  }

  return payload;
}

export const authApi = {
  login: (credentials) => apiRequest('/auth/login', { method: 'POST', body: credentials }),
  register: (data) => apiRequest('/auth/register', { method: 'POST', body: data }),
};

export const policiesApi = {
  list: (token) => apiRequest('/policies', { token }),
  get: (id, token) => apiRequest(`/policies/${id}`, { token }),
  create: (data, token) => apiRequest('/policies', { method: 'POST', body: data, token }),
  update: (id, data, token) => apiRequest(`/policies/${id}`, { method: 'PUT', body: data, token }),
  remove: (id, token) => apiRequest(`/policies/${id}`, { method: 'DELETE', token }),
};

export const claimsApi = {
  list: (token) => apiRequest('/claims', { token }),
  get: (id, token) => apiRequest(`/claims/${id}`, { token }),
  submit: (data, token) => apiRequest('/claims', { method: 'POST', body: data, token }),
  approve: (id, token) => apiRequest(`/claims/${id}/approve`, { method: 'POST', token }),
  reject: (id, token) => apiRequest(`/claims/${id}/reject`, { method: 'POST', token }),
};

export const settlementsApi = {
  list: (token) => apiRequest('/settlements', { token }),
  get: (id, token) => apiRequest(`/settlements/${id}`, { token }),
  create: (data, token) => apiRequest('/settlements', { method: 'POST', body: data, token }),
  pay: (id, token) => apiRequest(`/settlements/${id}/pay`, { method: 'POST', token }),
};

export const gatewayApi = {
  stats: () => apiRequest('/gateway/stats'),
};

