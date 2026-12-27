const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';
let accessTokenProvider = null;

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
  return requestJson(`${API_BASE_URL}/auth/local/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  });
}

export function registerLocalUser(username, displayName, password) {
  return requestJson(`${API_BASE_URL}/auth/local/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, displayName, password })
  });
}

export function resetLocalPassword(username, currentPassword, newPassword) {
  return requestJson(`${API_BASE_URL}/auth/local/reset-password`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, currentPassword, newPassword })
  });
}

export function getLocalUserSession(token) {
  return requestJson(`${API_BASE_URL}/auth/local/session`, {
    headers: { Authorization: `Bearer ${token}` }
  });
}

export function logoutLocalUser(token) {
  return requestJson(`${API_BASE_URL}/auth/local/logout`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` }
  });
}

export async function checkBackend() {
  const response = await fetch(`${API_BASE_URL}/health`);
  if (!response.ok) {
    throw new Error('Backend health check failed');
  }
  return response.json();
}

export async function getMessages() {
  return requestJson(`${API_BASE_URL}/messages`);
}

export function createMessage(message) {
  return requestJson(`${API_BASE_URL}/messages`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(message)
  });
}

export function deleteMessage(id) {
  return requestJson(`${API_BASE_URL}/messages/${id}`, {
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
  return requestJson(`${API_BASE_URL}/ai/providers`);
}

export function sendAiChat(provider, messages) {
  return requestJson(`${API_BASE_URL}/ai/chat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ provider, messages })
  });
}

export function generateAiImage(provider, prompt, aspectRatio) {
  return requestJson(`${API_BASE_URL}/ai/image`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ provider, prompt, aspectRatio })
  });
}

export function getChannelStatus() {
  return requestJson(`${API_BASE_URL}/channels/status`);
}

export function getRecentActivity() {
  return requestJson(`${API_BASE_URL}/activity`);
}

export function getUnresolvedOutboundActions() {
  return requestJson(`${API_BASE_URL}/outbound-actions/unresolved`);
}

export function reconcileOutboundAction(id, outcome, providerReference) {
  return requestJson(`${API_BASE_URL}/outbound-actions/${id}/reconciliation`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      outcome,
      providerReference: providerReference.trim() || null
    })
  });
}

export function generateDraft(id, provider) {
  return requestJson(`${API_BASE_URL}/messages/${id}/draft?provider=${encodeURIComponent(provider)}`, {
    method: 'POST'
  });
}

export function updateMessageStatus(id, status) {
  return requestJson(`${API_BASE_URL}/messages/${id}/status?value=${encodeURIComponent(status)}`, {
    method: 'PATCH'
  });
}

export function sendWhatsAppMessage(id, phoneNumber) {
  return requestJson(`${API_BASE_URL}/messages/${id}/whatsapp`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': outboundIdempotencyKey(id, 'WHATSAPP')
    },
    body: JSON.stringify({ phoneNumber })
  });
}

export function placeVoiceCall(id, phoneNumber) {
  return requestJson(`${API_BASE_URL}/messages/${id}/call`, {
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
