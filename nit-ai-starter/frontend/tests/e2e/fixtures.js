export const seededMessages = [
  {
    id: 101,
    sender: 'Avery',
    channel: 'WhatsApp',
    messageText: 'Can we move our meeting to tomorrow?',
    draft: '',
    status: 'PENDING'
  },
  {
    id: 102,
    sender: 'Jordan',
    channel: 'Email',
    messageText: 'Please confirm you received the document.',
    draft: 'Thanks, I received the document.',
    status: 'PENDING'
  }
];

export async function installApiMocks(page, initialMessages = seededMessages, options = {}) {
  const {
    providerStatusCode = 200,
    channelStatusCode = 200,
    createMessageError = null,
    outboundOutcome = 'SUCCEEDED',
    delayHealth = false,
    unresolvedActions = [],
    initialActivities = [],
    nvidiaConfigured = true,
    chatResponseError = null
  } = options;
  let releaseHealth;
  const healthGate = new Promise((resolve) => {
    releaseHealth = resolve;
  });
  const state = {
    messages: initialMessages.map((message) => ({ ...message })),
    activities: initialActivities.map((activity) => ({ ...activity })),
    outboundActions: unresolvedActions.map((action) => ({ ...action })),
    reconciliations: [],
    sends: [],
    calls: [],
    drafts: [],
    chatRequests: [],
    imageRequests: [],
    loginAttempts: [],
    registrationAttempts: [],
    accounts: new Map(),
    currentAccount: null,
    logoutCount: 0,
    releaseHealth: () => releaseHealth()
  };

  const recordActivity = (messageId, eventType) => {
    state.activities.unshift({
      id: Math.max(0, ...state.activities.map((activity) => activity.id)) + 1,
      messageId,
      eventType,
      outcome: 'SUCCESS',
      correlationId: 'test-correlation-id',
      createdAt: new Date().toISOString()
    });
  };

  await page.route('**/api/v1/**', async (route) => {
    const request = route.request();
    const url = new URL(request.url());
    const messagePath = url.pathname.match(/\/messages\/(\d+)(?:\/(draft|status|whatsapp|call))?$/);

    if (request.method() === 'OPTIONS') {
      return route.fulfill({
        status: 204,
        headers: {
          'Access-Control-Allow-Origin': request.headers().origin || 'http://127.0.0.1:3000',
          'Access-Control-Allow-Methods': 'GET, POST, PATCH, DELETE, OPTIONS',
          'Access-Control-Allow-Headers': 'authorization, content-type, idempotency-key'
        }
      });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/auth/local/register')) {
      const registration = request.postDataJSON();
      const username = registration.username.trim().toLowerCase();
      state.registrationAttempts.push(username);
      if (state.accounts.has(username)) {
        return route.fulfill({
          status: 409,
          contentType: 'application/problem+json',
          body: JSON.stringify({ detail: 'An account already exists for this username.', code: 'ACCOUNT_EXISTS' })
        });
      }
      const account = { username, displayName: registration.displayName, password: registration.password };
      state.accounts.set(username, account);
      state.currentAccount = account;
      return route.fulfill({
        status: 201,
        json: {
          accessToken: 'e2e-local-access-token',
          username: account.username,
          displayName: account.displayName,
          tokenType: 'Bearer',
          expiresIn: 28800
        }
      });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/auth/local/login')) {
      const credentials = request.postDataJSON();
      const username = credentials.username.trim().toLowerCase();
      state.loginAttempts.push(username);
      const account = state.accounts.get(username);
      if (!account || account.password !== credentials.password) {
        return route.fulfill({
          status: 401,
          contentType: 'application/problem+json',
          body: JSON.stringify({ detail: 'The username or password is incorrect.', code: 'INVALID_CREDENTIALS' })
        });
      }
      state.currentAccount = account;
      return route.fulfill({
        json: {
          accessToken: 'e2e-local-access-token',
          username: account.username,
          displayName: account.displayName,
          tokenType: 'Bearer',
          expiresIn: 28800
        }
      });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/auth/local/reset-password')) {
      const payload = request.postDataJSON();
      const username = payload.username.trim().toLowerCase();
      const account = state.accounts.get(username);
      if (!account || account.password !== payload.currentPassword) {
        return route.fulfill({
          status: 401,
          contentType: 'application/problem+json',
          body: JSON.stringify({ detail: 'The username or current password is incorrect.', code: 'INVALID_CREDENTIALS' })
        });
      }
      account.password = payload.newPassword;
      state.currentAccount = account;
      return route.fulfill({
        json: {
          accessToken: 'e2e-local-access-token',
          username: account.username,
          displayName: account.displayName,
          tokenType: 'Bearer',
          expiresIn: 28800
        }
      });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/auth/local/session')) {
      if (request.headers().authorization !== 'Bearer e2e-local-access-token') {
        return route.fulfill({
          status: 401,
          contentType: 'application/problem+json',
          body: JSON.stringify({ detail: 'The local development session is no longer valid.', code: 'SESSION_EXPIRED' })
        });
      }
      return route.fulfill({ json: { username: state.currentAccount.username, displayName: state.currentAccount.displayName, expiresIn: 28800 } });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/auth/local/logout')) {
      if (request.headers().authorization !== 'Bearer e2e-local-access-token') {
        return route.fulfill({ status: 401, json: { detail: 'Authentication is required.' } });
      }
      state.logoutCount += 1;
      return route.fulfill({ status: 204 });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/health')) {
      if (delayHealth) {
        await healthGate;
      }
      return route.fulfill({ json: { status: 'UP' } });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/messages')) {
      return route.fulfill({ json: state.messages });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/messages')) {
      if (createMessageError) {
        return route.fulfill({
          status: createMessageError.status,
          contentType: 'application/problem+json',
          body: JSON.stringify(createMessageError.body)
        });
      }
      const nextId = Math.max(0, ...state.messages.map((message) => message.id)) + 1;
      const created = {
        ...request.postDataJSON(),
        id: nextId,
        draft: null,
        status: 'PENDING',
        createdAt: new Date().toISOString()
      };
      state.messages.unshift(created);
      recordActivity(nextId, 'MESSAGE_CREATED');
      return route.fulfill({ status: 201, json: created });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/activity')) {
      return route.fulfill({ json: state.activities });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/outbound-actions/unresolved')) {
      return route.fulfill({ json: state.outboundActions });
    }
    const reconciliationPath = url.pathname.match(/\/outbound-actions\/(\d+)\/reconciliation$/);
    if (request.method() === 'PATCH' && reconciliationPath) {
      const action = state.outboundActions.find((item) => item.actionId === Number(reconciliationPath[1]));
      if (!action) {
        return route.fulfill({ status: 404, json: { detail: 'Outbound action not found' } });
      }
      const reconciliation = request.postDataJSON();
      state.reconciliations.push({ actionId: action.actionId, ...reconciliation });
      state.outboundActions = state.outboundActions.filter((item) => item.actionId !== action.actionId);
      recordActivity(action.messageId, 'OUTBOUND_ACTION_RECONCILED');
      return route.fulfill({ json: { ...action, state: reconciliation.outcome } });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/ai/providers')) {
      if (providerStatusCode >= 400) {
        return route.fulfill({ status: providerStatusCode, json: { detail: 'Provider status unavailable' } });
      }
      return route.fulfill({
        json: [
          { id: 'openai', name: 'ChatGPT', configured: true, model: 'gpt-test' },
          { id: 'anthropic', name: 'Claude', configured: false, model: 'claude-test' },
          { id: 'gemini', name: 'Gemini', configured: false, model: 'gemini-test' },
          { id: 'deepseek', name: 'DeepSeek', configured: false, model: 'deepseek-test' },
          { id: 'perplexity', name: 'Perplexity', configured: false, model: 'sonar-test' },
          { id: 'nvidia', name: 'NVIDIA', configured: nvidiaConfigured, model: 'nvidia/nemotron-3.5-lightning-30b-a3b' }
        ]
      });
    }
    if (request.method() === 'GET' && url.pathname.endsWith('/channels/status')) {
      if (channelStatusCode >= 400) {
        return route.fulfill({ status: channelStatusCode, json: { detail: 'Channel status unavailable' } });
      }
      return route.fulfill({ json: { whatsappConfigured: true, voiceConfigured: true } });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/ai/chat')) {
      const chat = request.postDataJSON();
      state.chatRequests.push(chat);
      if (chatResponseError) {
        return route.fulfill({
          status: chatResponseError.status,
          contentType: 'application/problem+json',
          body: JSON.stringify(chatResponseError.body)
        });
      }
      const latestUserMessage = chat.messages[chat.messages.length - 1].content;
      return route.fulfill({
        json: { provider: chat.provider, reply: `Reply from ${chat.provider} to: ${latestUserMessage}` }
      });
    }
    if (request.method() === 'POST' && url.pathname.endsWith('/ai/image')) {
      const payload = request.postDataJSON();
      state.imageRequests.push(payload);
      return route.fulfill({
        json: {
          provider: payload.provider,
          model: 'black-forest-labs/flux.1-schnell',
          mimeType: 'image/png',
          imageBase64: 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
          prompt: payload.prompt
        }
      });
    }
    if (!messagePath) {
      return route.fulfill({ status: 404, json: { message: 'Not found' } });
    }

    const message = state.messages.find((item) => item.id === Number(messagePath[1]));
    if (!message) {
      return route.fulfill({ status: 404, json: { message: 'Message not found' } });
    }

    const action = messagePath[2];
    if (request.method() === 'DELETE' && !action) {
      state.messages = state.messages.filter((item) => item.id !== message.id);
      recordActivity(message.id, 'MESSAGE_DELETED');
      return route.fulfill({ status: 204 });
    }
    if (request.method() === 'POST' && action === 'draft') {
      const provider = url.searchParams.get('provider');
      const draft = `Draft from ${provider}`;
      state.drafts.push({ messageId: message.id, provider });
      message.draft = draft;
      message.status = 'PENDING';
      recordActivity(message.id, 'DRAFT_GENERATED');
      return route.fulfill({ json: message });
    }
    if (request.method() === 'PATCH' && action === 'status') {
      message.status = url.searchParams.get('value');
      const eventType = message.status === 'APPROVED'
        ? 'MESSAGE_APPROVED'
        : message.status === 'PENDING'
          ? 'MESSAGE_APPROVAL_REVOKED'
          : 'MESSAGE_REJECTED';
      recordActivity(message.id, eventType);
      return route.fulfill({ json: message });
    }
    if (request.method() === 'POST' && action === 'whatsapp') {
      state.sends.push({
        messageId: message.id,
        idempotencyKey: request.headers()['idempotency-key'],
        ...request.postDataJSON()
      });
      if (outboundOutcome === 'UNKNOWN') {
        state.outboundActions.unshift({
          actionId: 501,
          messageId: message.id,
          channel: 'WHATSAPP',
          state: 'UNKNOWN',
          failureCode: 'UPSTREAM_TIMEOUT',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString()
        });
        return route.fulfill({
          status: 503,
          contentType: 'application/problem+json',
          body: JSON.stringify({
            detail: 'The provider outcome is unknown.',
            code: 'OUTBOUND_ACTION_UNKNOWN',
            actionId: 501,
            actionState: 'UNKNOWN',
            correlationId: 'test-correlation-id'
          })
        });
      }
      recordActivity(message.id, 'WHATSAPP_SENT');
      return route.fulfill({
        json: {
          actionId: 501,
          messageId: message.id,
          channel: 'WHATSAPP',
          state: 'SUCCEEDED',
          providerReference: '***age-id'
        }
      });
    }
    if (request.method() === 'POST' && action === 'call') {
      state.calls.push({
        messageId: message.id,
        idempotencyKey: request.headers()['idempotency-key'],
        ...request.postDataJSON()
      });
      recordActivity(message.id, 'VOICE_CALL_STARTED');
      return route.fulfill({
        json: {
          actionId: 502,
          messageId: message.id,
          channel: 'VOICE',
          state: 'SUCCEEDED',
          providerReference: '***all-id'
        }
      });
    }
    return route.fulfill({ status: 405, json: { message: 'Method not allowed' } });
  });

  return state;
}

export async function signInLocalAccount(page) {
  const identity = {
    username: `test-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    displayName: 'Browser Test User',
    password: `test-only-${Date.now()}-pass`
  };
  await page.goto('/');
  await page.getByRole('button', { name: 'Create an account', exact: true }).click();
  await page.getByLabel('Name', { exact: true }).fill(identity.displayName);
  await page.getByLabel('Username').fill(identity.username);
  await page.getByLabel('Password').fill(identity.password);
  await page.locator('.local-login-form').getByRole('button', { name: 'Create account', exact: true }).click();
  await page.getByRole('navigation', { name: 'Workspace' }).waitFor();
  return identity;
}
