import { expect, test } from '@playwright/test';
import { installApiMocks, seededMessages, signInLocalAccount } from './fixtures.js';

test('sends or calls only after approval and a recipient is entered', async ({ page }) => {
  const approvedMessage = {
    ...seededMessages[0],
    draft: 'Approved reply',
    status: 'APPROVED'
  };
  const state = await installApiMocks(page, [approvedMessage]);

  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ }).click();
  const card = page.locator('.message-card').filter({ hasText: approvedMessage.messageText });
  const recipient = card.getByLabel('Recipient phone number');
  const sendButton = card.getByRole('button', { name: 'Send WhatsApp' });
  await expect(sendButton).toBeDisabled();
  await recipient.fill('not-a-phone-number');
  await expect(sendButton).toBeDisabled();
  await recipient.fill('+14155552671');

  await expect(sendButton).toBeEnabled();
  await sendButton.click();
  await expect(card.getByText(/WhatsApp message sent/)).toBeVisible();
  expect(state.sends).toHaveLength(1);
  expect(state.sends[0]).toMatchObject({ messageId: 101, phoneNumber: '+14155552671' });
  expect(state.sends[0].idempotencyKey).toMatch(
    /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
  );

  await card.getByRole('button', { name: 'Call and read draft' }).click();
  await expect(card.getByText(/Call started/)).toBeVisible();
  expect(state.calls).toHaveLength(1);
  expect(state.calls[0]).toMatchObject({ messageId: 101, phoneNumber: '+14155552671' });
  expect(state.calls[0].idempotencyKey).toMatch(
    /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i
  );
});

test('retains the same idempotency key when an action outcome is unknown', async ({ page }) => {
  const approvedMessage = {
    ...seededMessages[0],
    draft: 'Approved reply',
    status: 'APPROVED'
  };
  const state = await installApiMocks(page, [approvedMessage], { outboundOutcome: 'UNKNOWN' });

  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ }).click();
  const card = page.locator('.message-card').filter({ hasText: approvedMessage.messageText });
  await card.getByLabel('Recipient phone number').fill('+14155552671');

  await card.getByRole('button', { name: 'Send WhatsApp' }).click();
  await expect(card.getByText(/outcome is unknown/i)).toBeVisible();
  await card.getByRole('button', { name: 'Send WhatsApp' }).click();

  expect(state.sends).toHaveLength(2);
  expect(state.sends[1].idempotencyKey).toBe(state.sends[0].idempotencyKey);
});
