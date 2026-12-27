import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('creates a pending message from the dashboard', async ({ page }) => {
  const api = await installApiMocks(page, []);
  await signInLocalAccount(page);
  const navigation = page.getByRole('navigation', { name: 'Workspace' });
  await navigation.getByRole('button', { name: /Approval inbox/ }).click();

  await page.getByLabel('Sender').fill('Casey');
  await page.getByLabel('Channel').fill('Email');
  await page.getByLabel('Incoming message').fill('Can you confirm the delivery date?');
  await page.getByRole('button', { name: 'Add to inbox' }).click();

  await expect(page.getByText('Casey', { exact: true })).toBeVisible();
  await expect(page.getByText('Needs review', { exact: true })).toBeVisible();
  await navigation.getByRole('button', { name: 'Activity report' }).click();
  await expect(page.getByRole('table', { name: 'Recent activity report' })).toContainText('message created');
  expect(api.messages).toHaveLength(1);
  expect(api.messages[0]).toMatchObject({
    sender: 'Casey',
    channel: 'Email',
    messageText: 'Can you confirm the delivery date?',
    status: 'PENDING'
  });
});

test('shows safe problem details and request ID for an API error', async ({ page }) => {
  await installApiMocks(page, [], {
    createMessageError: {
      status: 409,
      body: {
        type: 'about:blank',
        title: 'Conflict',
        status: 409,
        detail: 'The request conflicts with the current resource state.',
        code: 'STATE_CONFLICT',
        correlationId: 'request-correlation-id'
      }
    }
  });
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ }).click();

  await page.getByLabel('Sender').fill('Casey');
  await page.getByLabel('Channel').fill('Email');
  await page.getByLabel('Incoming message').fill('Can you confirm the delivery date?');
  await page.getByRole('button', { name: 'Add to inbox' }).click();

  await expect(page.locator('.action-feedback[role="alert"]'))
    .toContainText('The request conflicts with the current resource state. [STATE_CONFLICT] (Request ID: request-correlation-id)');
  await expect(page.getByText('Casey', { exact: true })).toHaveCount(0);
});

test('deletes a message from the approval inbox and records deletion activity', async ({ page }) => {
  const api = await installApiMocks(page);
  await signInLocalAccount(page);
  const navigation = page.getByRole('navigation', { name: 'Workspace' });
  await navigation.getByRole('button', { name: /Approval inbox/ }).click();

  await expect(page.getByText('Avery', { exact: true })).toBeVisible();
  await page.locator('.message-card').filter({ hasText: 'Avery' }).getByRole('button', { name: 'Delete' }).click();
  await expect(page.locator('.message-card').filter({ hasText: 'Avery' })).toHaveCount(0);
  expect(api.messages.some((m) => m.sender === 'Avery')).toBe(false);

  await navigation.getByRole('button', { name: 'Activity report' }).click();
  await expect(page.getByRole('table', { name: 'Recent activity report' })).toContainText('message deleted');
});
