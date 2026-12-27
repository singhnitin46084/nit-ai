import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('rejecting a message does not send it or place a call', async ({ page }) => {
  const state = await installApiMocks(page);

  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ }).click();
  const rejectedCard = page.locator('.message-card').filter({ hasText: 'Please confirm you received the document.' });
  await rejectedCard.getByRole('button', { name: 'Reject' }).click();

  await expect(rejectedCard.getByText('REJECTED', { exact: true })).toBeVisible();
  await expect(rejectedCard.getByText('Rejected. No message was sent and no call was made.')).toBeVisible();
  expect(state.sends).toHaveLength(0);
  expect(state.calls).toHaveLength(0);
});

test('revoking approval returns a draft to review before any outbound action', async ({ page }) => {
  const state = await installApiMocks(page);

  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ }).click();
  const approvedCard = page.locator('.message-card').filter({ hasText: 'Please confirm you received the document.' });
  await approvedCard.getByRole('button', { name: 'Approve', exact: true }).click();
  await expect(approvedCard.getByText('APPROVED', { exact: true })).toBeVisible();

  await approvedCard.getByRole('button', { name: 'Revoke approval' }).click();

  await expect(approvedCard.getByText('Needs review')).toBeVisible();
  await expect(approvedCard.getByText('Approval revoked. Review the draft before approving it again.')).toBeVisible();
  expect(state.sends).toHaveLength(0);
  expect(state.calls).toHaveLength(0);
});
