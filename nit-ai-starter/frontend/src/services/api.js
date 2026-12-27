const DEFAULT_API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\/+$/, '');
const CUSTOM_API_BASE_STORAGE_KEY = 'nit-ai:api-base-url';
let accessTokenProvider = null;

export function getApiBaseUrl() {
  try {
    const saved = window.localStorage.getItem(CUSTOM_API_BASE_STORAGE_KEY);
    if (saved) {
      return saved;
    }
  } catch {
    // Ignore storage access errors in restricted contexts.
  }
  return DEFAULT_API_BASE_URL;
}

export function setCustomApiBaseUrl(url) {
  const trimmed = (url || '').trim().replace(/\/+$/, '');
  if (!trimmed) {
    window.localStorage.removeItem(CUSTOM_API_BASE_STORAGE_KEY);
    return DEFAULT_API_BASE_URL;
  }
  let normalized = trimmed;
  if (!normalized.endsWith('/api/v1')) {
    normalized = `${normalized}/api/v1`;
  }
  if (!/^https:\/\/|^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?\//i.test(normalized)) {
    throw new Error('Backend URL must use https:// (or http://localhost / http://127.0.0.1).');
  }
  window.localStorage.setItem(CUSTOM_API_BASE_STORAGE_KEY, normalized);
  return normalized;
}

export function setAccessTokenProvider(provider) {
  accessTokenProvider = provider;
}

async function apiFetch(url, options = {}) {
  const headers = new Headers(options.headers || {});
  if (accessTokenProvider && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${await accessTokenProvider()}`);
  }
  return fetch(url, { ...options, headers });
}

export function authenticateLocalUser(username, password) {
  return requestJson(`${getApiBaseUrl()}/auth/local/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  });
}

export function registerLocalUser(username, displayName, password) {
  return requestJson(`${getApiBaseUrl()}/auth/local/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, displayName, password })
  });
}

export function resetLocalPassword(username, currentPassword, newPassword) {
  return requestJson(`${getApiBaseUrl()}/auth/local/reset-password`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, currentPassword, newPassword })
  });
}

export function getLocalUserSession(token) {
  return requestJson(`${getApiBaseUrl()}/auth/local/session`, {
    headers: { Authorization: `Bearer ${token}` }
  });
}

export function logoutLocalUser(token) {
  return requestJson(`${getApiBaseUrl()}/auth/local/logout`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` }
  });
}

export async function checkBackend() {
  const response = await fetch(`${getApiBaseUrl()}/health`);
  if (!response.ok) {
    throw new Error('Backend health check failed');
  }
  return response.json();
}

export async function getMessages() {
  return requestJson(`${getApiBaseUrl()}/messages`);
}

export function createMessage(message) {
  return requestJson(`${getApiBaseUrl()}/messages`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(message)
  });
}

export function deleteMessage(id) {
  return requestJson(`${getApiBaseUrl()}/messages/${id}`, {
    method: 'DELETE'
  });
}

async function requestJson(url, options) {
  const response = await apiFetch(url, options);
  const contentType = response.headers.get('content-type') || '';
  const body = response.status !== 204 && contentType.includes('json')
    ? await response.json()
    : {};
  if (!response.ok) {
    const detail = body.detail || body.message || `Request failed (${response.status})`;
    const code = body.code ? ` [${body.code}]` : '';
    const correlationId = body.correlationId || response.headers.get('X-Correlation-ID');
    const requestId = correlationId ? ` (Request ID: ${correlationId})` : '';
    const error = new Error(`${detail}${code}${requestId}`);
    error.code = body.code;
    error.actionId = body.actionId;
    error.actionState = body.actionState;
    throw error;
  }
  return body;
}

export function getAiProviders() {
  return requestJson(`${getApiBaseUrl()}/ai/providers`);
}

export function sendAiChat(provider, messages) {
  return requestJson(`${getApiBaseUrl()}/ai/chat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ provider, messages })
  });
}

export function generateAiImage(provider, prompt, aspectRatio) {
  return requestJson(`${getApiBaseUrl()}/ai/image`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ provider, prompt, aspectRatio })
  });
}

export function getChannelStatus() {
  return requestJson(`${getApiBaseUrl()}/channels/status`);
}

export function getRecentActivity() {
  return requestJson(`${getApiBaseUrl()}/activity`);
}

export function getUnresolvedOutboundActions() {
  return requestJson(`${getApiBaseUrl()}/outbound-actions/unresolved`);
}

export function reconcileOutboundAction(id, outcome, providerReference) {
  return requestJson(`${getApiBaseUrl()}/outbound-actions/${id}/reconciliation`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      outcome,
      providerReference: providerReference.trim() || null
    })
  });
}

export function generateDraft(id, provider) {
  return requestJson(`${getApiBaseUrl()}/messages/${id}/draft?provider=${encodeURIComponent(provider)}`, {
    method: 'POST'
  });
}

export function updateMessageStatus(id, status) {
  return requestJson(`${getApiBaseUrl()}/messages/${id}/status?value=${encodeURIComponent(status)}`, {
    method: 'PATCH'
  });
}

export function sendWhatsAppMessage(id, phoneNumber) {
  return requestJson(`${getApiBaseUrl()}/messages/${id}/whatsapp`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': outboundIdempotencyKey(id, 'WHATSAPP')
    },
    body: JSON.stringify({ phoneNumber })
  });
}

export function placeVoiceCall(id, phoneNumber) {
  return requestJson(`${getApiBaseUrl()}/messages/${id}/call`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': outboundIdempotencyKey(id, 'VOICE')
    },
    body: JSON.stringify({ phoneNumber })
  });
}

export function clearOutboundIdempotencyKey(id, channel) {
  sessionStorage.removeItem(`nit-ai:outbound:${channel}:${id}`);
}

function outboundIdempotencyKey(id, channel) {
  const storageKey = `nit-ai:outbound:${channel}:${id}`;
  let key = sessionStorage.getItem(storageKey);
  if (!key) {
    key = crypto.randomUUID();
    sessionStorage.setItem(storageKey, key);
  }
  return key;
}
