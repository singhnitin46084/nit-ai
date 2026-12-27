import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('login page shows brand lockup, footer, and 5 social platforms with SVG icons', async ({ page }) => {
  await installApiMocks(page);
  await page.goto('/');

  await expect(page.locator('.auth-header .brand-lockup')).toBeVisible();
  await expect(page.locator('.auth-footer .brand-lockup')).toBeVisible();

  const socialButtons = page.getByRole('group', { name: 'Social sign-in options' }).getByRole('button');
  await expect(socialButtons).toHaveCount(5);
  await expect(page.locator('.social-login-button svg')).toHaveCount(5);
});

test('chat module supports quick prompts and image prompt studio mode', async ({ page }) => {
  const state = await installApiMocks(page);
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();

  // Quick prompt chip populates chat composer
  await page.getByRole('button', { name: 'Summarize my pending messages concisely.' }).click();
  await expect(page.getByRole('textbox', { name: 'Message', exact: true }))
    .toHaveValue('Summarize my pending messages concisely.');

  // Switch to Image prompt studio and generate a structured visual prompt via mocked backend
  await page.getByRole('button', { name: 'Image prompt studio' }).click();
  await page.getByLabel('Image subject').fill('Minimalist workspace desk at sunrise');
  await page.getByLabel('Visual style').selectOption('Minimalist 3D render');
  await page.getByLabel('Aspect ratio').selectOption('16:9');
  await page.getByRole('button', { name: 'Generate image prompt' }).click();

  await expect(page.getByText(/Reply from nvidia to: Design a production-ready image generation prompt/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Copy' })).toBeVisible();
  expect(state.chatRequests).toHaveLength(1);
  expect(state.chatRequests[0].messages[0].content).toContain('16:9 aspect ratio, Minimalist 3D render style');

  await expect(page.locator('.workspace-footer .brand-lockup')).toBeVisible();
});

test('exposes mobile app icons, PWA manifest, and Open Graph share preview metadata', async ({ page, request }) => {
  await installApiMocks(page);
  await page.goto('/');

  await expect(page.locator('link[rel="manifest"]')).toHaveAttribute('href', '/manifest.webmanifest');
  await expect(page.locator('link[rel="apple-touch-icon"]')).toHaveAttribute('href', '/apple-touch-icon.png');
  await expect(page.locator('meta[property="og:title"]')).toHaveAttribute('content', /NIT AI/);
  await expect(page.locator('meta[property="og:image"]')).toHaveAttribute('content', '/og-preview.png');
  await expect(page.locator('meta[name="twitter:card"]')).toHaveAttribute('content', 'summary_large_image');

  for (const assetPath of [
    '/manifest.webmanifest',
    '/favicon.svg',
    '/favicon-32.png',
    '/icon-192.png',
    '/icon-512.png',
    '/apple-touch-icon.png',
    '/og-preview.png'
  ]) {
    const response = await request.get(assetPath);
    expect(response.status(), `Expected 200 for ${assetPath}`).toBe(200);
  }
});
