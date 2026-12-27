import { expect, test } from '@playwright/test';
import { signInLocalAccount } from './fixtures.js';

test('attaches a supplied access token to protected API requests', async ({ page }) => {
  const requests = [];
  let account;
  await page.route('**/api/v1/**', async (route) => {
    const request = route.request();
    const origin = request.headers().origin;
    if (request.method() === 'OPTIONS') {
      return route.fulfill({
        status: 200,
        headers: {
          'Access-Control-Allow-Origin': origin,
          'Access-Control-Allow-Methods': 'GET, POST, PATCH, DELETE, OPTIONS',
          'Access-Control-Allow-Headers': 'authorization, content-type'
        },
        body: ''
      });
    }
    requests.push({
      path: new URL(request.url()).pathname,
      authorization: request.headers().authorization
    });
    const path = new URL(request.url()).pathname;
    if (request.method() === 'POST' && path.endsWith('/auth/local/register')) {
      account = request.postDataJSON();
      return route.fulfill({
        status: 201,
        json: {
          accessToken: 'e2e-local-access-token',
          username: account.username,
          displayName: account.displayName,
          tokenType: 'Bearer',
          expiresIn: 28800
        },
        headers: { 'Access-Control-Allow-Origin': origin }
      });
    }
    if (request.method() === 'GET' && path.endsWith('/auth/local/session')) {
      return route.fulfill({
        json: { username: account.username, displayName: account.displayName, expiresIn: 28800 },
        headers: { 'Access-Control-Allow-Origin': origin }
      });
    }
    if (request.method() === 'POST' && path.endsWith('/auth/local/logout')) {
      return route.fulfill({ status: 204, headers: { 'Access-Control-Allow-Origin': origin } });
    }
    if (path.endsWith('/health')) {
      return route.fulfill({
        json: { status: 'UP' },
        headers: { 'Access-Control-Allow-Origin': origin }
      });
    }
    return route.fulfill({ json: [], headers: { 'Access-Control-Allow-Origin': origin } });
  });

  await signInLocalAccount(page);
  await page.evaluate(async () => {
    const api = await import('/src/services/api.js');
    api.setAccessTokenProvider(async () => 'test-access-token');
    await api.getMessages();
  });

  expect(requests.some((request) => request.path.endsWith('/health') && !request.authorization)).toBe(true);
  expect(requests.some(
    (request) => request.path.endsWith('/messages') && request.authorization === 'Bearer test-access-token'
  )).toBe(true);
});
