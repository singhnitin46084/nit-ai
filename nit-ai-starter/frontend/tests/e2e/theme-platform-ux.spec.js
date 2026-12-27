import { expect, test } from '@playwright/test';
import { installApiMocks, seededMessages, signInLocalAccount } from './fixtures.js';

test('global theme cycles between auto, light, and dark and persists across reload', async ({ page }) => {
  await installApiMocks(page, seededMessages);
  await page.goto('/');

  const toggle = page.getByRole('button', { name: /Switch theme/ });
  await expect(toggle).toBeVisible();
  await expect(page.locator('html')).toHaveAttribute('data-theme-preference', 'system');

  await toggle.click();
  await expect(page.locator('html')).toHaveAttribute('data-theme-preference', 'light');
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'light');

  await toggle.click();
  await expect(page.locator('html')).toHaveAttribute('data-theme-preference', 'dark');
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

  await page.reload();
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

  await signInLocalAccount(page);
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
  await expect(page.getByRole('button', { name: /Switch theme/ })).toBeVisible();
});

const PLATFORM_VIEWPORTS = [
  { name: 'desktop', width: 1280, height: 800 },
  { name: 'tablet', width: 768, height: 1024 },
  { name: 'mobile', width: 390, height: 844 }
];

for (const vp of PLATFORM_VIEWPORTS) {
  test(`dark theme and touch/layout optimization on ${vp.name} (${vp.width}x${vp.height})`, async ({ page }) => {
    const errors = [];
    page.on('pageerror', (err) => errors.push(err.message));

    await page.setViewportSize({ width: vp.width, height: vp.height });
    await installApiMocks(page, seededMessages);
    await page.goto('/');

    const toggle = page.getByRole('button', { name: /Switch theme/ });
    await toggle.click();
    await toggle.click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

    await signInLocalAccount(page);
    await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overflow).toBeLessThanOrEqual(1);

    if (vp.name === 'mobile') {
      const box = await page.getByRole('button', { name: /Switch theme/ }).boundingBox();
      expect(box.height).toBeGreaterThanOrEqual(44);
    }

    expect(errors).toEqual([]);
  });
}
