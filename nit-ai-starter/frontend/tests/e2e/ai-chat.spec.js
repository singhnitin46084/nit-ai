import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('shows the configured NVIDIA model and renders the provider chat reply', async ({ page }) => {
  const state = await installApiMocks(page);
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();

  await expect(page.getByText('NVIDIA · nvidia/nemotron-3.5-lightning-30b-a3b · Configured')).toBeVisible();
  await page.getByRole('textbox', { name: 'Message', exact: true }).fill('How do I stop a process on Linux?');
  await page.getByRole('button', { name: 'Send message' }).click();

  await expect(page.getByText('Reply from nvidia to: How do I stop a process on Linux?')).toBeVisible();
  expect(state.chatRequests).toEqual([{
    provider: 'nvidia',
    messages: [{ role: 'user', content: 'How do I stop a process on Linux?', attachments: [], webSearch: false }]
  }]);
});

test('does not send a chat when the selected provider is unconfigured', async ({ page }) => {
  const state = await installApiMocks(page, undefined, { nvidiaConfigured: false });
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();

  await expect(page.getByText('NVIDIA · nvidia/nemotron-3.5-lightning-30b-a3b · API key missing')).toBeVisible();
  await page.getByRole('textbox', { name: 'Message', exact: true }).fill('This must not be sent.');
  await expect(page.getByRole('button', { name: 'Send message' })).toBeDisabled();
  expect(state.chatRequests).toHaveLength(0);
});

test('surfaces provider failures without fabricating an assistant reply', async ({ page }) => {
  const state = await installApiMocks(page, undefined, {
    chatResponseError: {
      status: 503,
      body: {
        detail: 'Configure NVIDIA_API_KEY to use this provider.',
        code: 'SERVICE_UNAVAILABLE'
      }
    }
  });
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();
  await page.getByRole('textbox', { name: 'Message', exact: true }).fill('Please answer this question.');
  await page.getByRole('button', { name: 'Send message' }).click();

  await expect(page.getByRole('alert')).toContainText('Configure NVIDIA_API_KEY');
  await expect(page.getByRole('log', { name: 'AI chat conversation' }).getByText('Please answer this question.')).toHaveCount(0);
  expect(state.chatRequests).toHaveLength(1);
  await expect(page.getByRole('textbox', { name: 'Message', exact: true }))
    .toHaveValue('Please answer this question.');
});

test('sends webSearch flag when Web search is checked and badges the reply', async ({ page }) => {
  const state = await installApiMocks(page);
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();

  await page.getByLabel('Web search').check();
  await page.getByRole('textbox', { name: 'Message', exact: true }).fill('What changed in Java 25?');
  await page.getByRole('button', { name: 'Send message' }).click();

  await expect(page.getByText('Reply from nvidia to: What changed in Java 25?')).toBeVisible();
  await expect(page.locator('.chat-web-badge').first()).toHaveText('Web search');
  expect(state.chatRequests[0].messages[0].webSearch).toBe(true);
});
