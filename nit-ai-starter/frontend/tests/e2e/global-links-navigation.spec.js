import { expect, test } from '@playwright/test';
import { installApiMocks, seededMessages, signInLocalAccount } from './fixtures.js';

test('supports browser forward and backward history across workspace pages and landing anchors', async ({ page }) => {
  await installApiMocks(page, seededMessages);
  await page.goto('/');

  // Landing anchor link (#features)
  await page.getByRole('link', { name: 'Features' }).click();
  await expect(page).toHaveURL(/#features$/);

  await signInLocalAccount(page);
  const nav = page.getByRole('navigation', { name: 'Workspace' });

  await nav.getByRole('button', { name: /Approval inbox/ }).click();
  await expect(page).toHaveURL(/#inbox$/);
  await expect(page.getByRole('heading', { name: 'Approval inbox', level: 2 })).toBeVisible();

  await nav.getByRole('button', { name: 'AI providers' }).click();
  await expect(page).toHaveURL(/#providers$/);
  await expect(page.getByRole('heading', { name: 'AI providers', level: 2 })).toBeVisible();

  await nav.getByRole('button', { name: 'Connected channels' }).click();
  await expect(page).toHaveURL(/#channels$/);
  await expect(page.getByRole('heading', { name: 'Connected channels', level: 2 })).toBeVisible();

  // Browser Back -> AI providers -> Approval inbox
  await page.goBack();
  await expect(page).toHaveURL(/#providers$/);
  await expect(page.getByRole('heading', { name: 'AI providers', level: 2 })).toBeVisible();

  await page.goBack();
  await expect(page).toHaveURL(/#inbox$/);
  await expect(page.getByRole('heading', { name: 'Approval inbox', level: 2 })).toBeVisible();

  // Browser Forward -> AI providers
  await page.goForward();
  await expect(page).toHaveURL(/#providers$/);
  await expect(page.getByRole('heading', { name: 'AI providers', level: 2 })).toBeVisible();
});

test('validates all internal, footer, and external weblinks across the webapp', async ({ page }) => {
  await installApiMocks(page, seededMessages, { nvidiaConfigured: false });
  await page.goto('/');

  // Verify landing links
  const landingLinks = await page.locator('a[href]').evaluateAll((anchors) =>
    anchors.map((a) => ({
      href: a.getAttribute('href'),
      target: a.getAttribute('target'),
      rel: a.getAttribute('rel')
    }))
  );
  expect(landingLinks.length).toBeGreaterThanOrEqual(2);
  for (const link of landingLinks) {
    expect(link.href).toBeTruthy();
  }

  await signInLocalAccount(page);

  // Check external link on AI providers (NVIDIA API catalog)
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();
  const nvidiaLink = page.getByRole('link', { name: 'NVIDIA API catalog' });
  await expect(nvidiaLink).toHaveAttribute('href', 'https://build.nvidia.com/');
  await expect(nvidiaLink).toHaveAttribute('target', '_blank');
  await expect(nvidiaLink).toHaveAttribute('rel', /noopener/);
  await expect(nvidiaLink).toHaveAttribute('rel', /noreferrer/);

  // Check external links on Connected channels
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'Connected channels' }).click();
  const metaLink = page.getByRole('link', { name: 'Meta WhatsApp Cloud API' });
  const twilioLink = page.getByRole('link', { name: 'Twilio Console' });
  await expect(metaLink).toHaveAttribute('href', 'https://developers.facebook.com/docs/whatsapp/cloud-api');
  await expect(metaLink).toHaveAttribute('rel', /noopener/);
  await expect(twilioLink).toHaveAttribute('href', 'https://console.twilio.com/');
  await expect(twilioLink).toHaveAttribute('rel', /noopener/);

  // Check footer internal navigation links
  const footerNav = page.getByRole('navigation', { name: 'Footer navigation' });
  await footerNav.getByRole('link', { name: 'Approval inbox' }).click();
  await expect(page).toHaveURL(/#inbox$/);
  await expect(page.getByRole('heading', { name: 'Approval inbox', level: 2 })).toBeVisible();

  await footerNav.getByRole('link', { name: 'Overview' }).click();
  await expect(page).toHaveURL(/#dashboard$/);
  await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
});
