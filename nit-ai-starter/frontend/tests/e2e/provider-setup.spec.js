import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('explains how to load the NVIDIA key when the backend reports it missing', async ({ page }) => {
  await installApiMocks(page, undefined, { nvidiaConfigured: false });
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();

  const nvidiaCard = page.locator('.provider-card').filter({ hasText: 'NVIDIA' });
  await expect(nvidiaCard.getByText('nvidia/nemotron-3.5-lightning-30b-a3b')).toBeVisible();
  await expect(nvidiaCard.getByText('API key missing')).toBeVisible();
  await expect(page.getByRole('note').filter({ hasText: 'NIT AI setup' })).toContainText('NVIDIA_API_KEY');
  await expect(page.getByRole('note').filter({ hasText: 'NIT AI setup' })).toContainText('%LOCALAPPDATA%');
});
