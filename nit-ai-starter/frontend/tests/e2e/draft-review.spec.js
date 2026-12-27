import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('selects NVIDIA, generates a draft, and explicitly approves it', async ({ page }) => {
  const state = await installApiMocks(page);

  await signInLocalAccount(page);
  await expect(page.getByText('Backend UP')).toBeVisible();

  const navigation = page.getByRole('navigation', { name: 'Workspace' });
  await navigation.getByRole('button', { name: 'AI providers' }).click();
  await page.getByLabel('Draft and chat provider').selectOption('nvidia');
  await navigation.getByRole('button', { name: /Approval inbox/ }).click();
  await expect(page.getByText('Can we move our meeting to tomorrow?')).toBeVisible();
  await page.getByRole('button', { name: 'Generate reply' }).first().click();
  await expect(page.getByText('Draft from nvidia')).toBeVisible();
  expect(state.drafts).toEqual([{ messageId: 101, provider: 'nvidia' }]);

  await page.getByRole('button', { name: 'Approve', exact: true }).first().click();
  await expect(page.getByText('APPROVED', { exact: true }).first()).toBeVisible();
  expect(state.sends).toHaveLength(0);
  expect(state.calls).toHaveLength(0);
});
