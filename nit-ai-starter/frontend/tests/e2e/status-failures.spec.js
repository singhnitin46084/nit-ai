import { expect, test } from '@playwright/test';
import { installApiMocks, seededMessages, signInLocalAccount } from './fixtures.js';

test('shows the loading state and provider/channel status errors', async ({ page }) => {
  const state = await installApiMocks(page, seededMessages, {
    providerStatusCode: 503,
    channelStatusCode: 503,
    delayHealth: true
  });

  await signInLocalAccount(page);
  await expect(page.getByText('Backend Checking...')).toBeVisible();

  state.releaseHealth();

  await expect(page.getByText('Backend UP')).toBeVisible();
  const navigation = page.getByRole('navigation', { name: 'Workspace' });
  await navigation.getByRole('button', { name: 'AI providers' }).click();
  await expect(page.getByText('Could not load AI provider status.')).toBeVisible();
  await navigation.getByRole('button', { name: 'Connected channels' }).click();
  await expect(page.getByText('Could not load channel status.')).toBeVisible();
  await navigation.getByRole('button', { name: /Approval inbox/ }).click();
  await expect(page.getByText(seededMessages[0].messageText)).toBeVisible();
});
