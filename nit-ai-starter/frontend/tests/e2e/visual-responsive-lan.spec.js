import { expect, test } from '@playwright/test';
import { installApiMocks, seededMessages, signInLocalAccount } from './fixtures.js';

const VIEWPORTS = [
  { name: 'desktop', width: 1280, height: 800 },
  { name: 'mobile', width: 390, height: 844 }
];

for (const viewport of VIEWPORTS) {
  test(`visual & responsive layout check on ${viewport.name} (${viewport.width}x${viewport.height})`, async ({ page }) => {
    const pageErrors = [];
    page.on('pageerror', (error) => pageErrors.push(error.message));

    await page.setViewportSize({ width: viewport.width, height: viewport.height });
    await installApiMocks(page, seededMessages);

    // 1. Landing / Local login screen
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
    const landingOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(landingOverflow).toBeLessThanOrEqual(1);
    await page.screenshot({ path: `test-results/visual/${viewport.name}-landing.png`, fullPage: true });

    // 2. Sign in and check Overview dashboard
    await signInLocalAccount(page);
    await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
    const overviewOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(overviewOverflow).toBeLessThanOrEqual(1);
    await page.screenshot({ path: `test-results/visual/${viewport.name}-overview.png`, fullPage: true });

    // 3. Approval inbox
    await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ }).click();
    await expect(page.getByRole('heading', { name: 'Approval inbox', level: 2 })).toBeVisible();
    const inboxOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(inboxOverflow).toBeLessThanOrEqual(1);
    await page.screenshot({ path: `test-results/visual/${viewport.name}-inbox.png`, fullPage: true });

    // 4. AI providers
    await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();
    await expect(page.getByRole('heading', { name: 'AI providers', level: 2 })).toBeVisible();
    const providersOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth
    );
    expect(providersOverflow).toBeLessThanOrEqual(1);
    await page.screenshot({ path: `test-results/visual/${viewport.name}-providers.png`, fullPage: true });

    expect(pageErrors).toEqual([]);
  });
}

test('recognizes loopback and private LAN hostnames for local auth while rejecting public hosts', async ({ page }) => {
  await installApiMocks(page);
  await page.goto('/');

  const results = await page.evaluate(async () => {
    const { isLocalOrLanHostname } = await import('/src/auth/AuthContext.jsx');
    return {
      localhost: isLocalOrLanHostname('localhost'),
      loopbackV4: isLocalOrLanHostname('127.0.0.1'),
      loopbackV6: isLocalOrLanHostname('::1'),
      lan192: isLocalOrLanHostname('192.168.1.5'),
      lan10: isLocalOrLanHostname('10.0.0.12'),
      lan172: isLocalOrLanHostname('172.16.4.20'),
      mdnsLocal: isLocalOrLanHostname('nitai-dev.local'),
      devTunnel: isLocalOrLanHostname('abc123-3000.inc1.devtunnels.ms'),
      githubCodespace: isLocalOrLanHostname('abc-3000.app.github.dev'),
      publicHost: isLocalOrLanHostname('app.example.com'),
      tunnelHost: isLocalOrLanHostname('nitai-preview.trycloudflare.com'),
      public172: isLocalOrLanHostname('172.32.0.1')
    };
  });

  expect(results).toEqual({
    localhost: true,
    loopbackV4: true,
    loopbackV6: true,
    lan192: true,
    lan10: true,
    lan172: true,
    mdnsLocal: true,
    devTunnel: true,
    githubCodespace: true,
    publicHost: false,
    tunnelHost: false,
    public172: false
  });
});
