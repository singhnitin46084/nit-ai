import { expect, test } from '@playwright/test';
import { installApiMocks, seededMessages, signInLocalAccount } from './fixtures.js';

const unresolvedActions = [
  {
    actionId: 501,
    messageId: 101,
    channel: 'WHATSAPP',
    state: 'UNKNOWN',
    failureCode: 'UPSTREAM_TIMEOUT',
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString()
  },
  {
    actionId: 502,
    messageId: 102,
    channel: 'VOICE',
    state: 'DISPATCHING',
    failureCode: null,
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString()
  }
];

const initialActivities = [
  {
    id: 1,
    messageId: 101,
    eventType: 'MESSAGE_APPROVED',
    outcome: 'SUCCESS',
    correlationId: 'success-correlation',
    createdAt: new Date().toISOString()
  },
  {
    id: 2,
    messageId: 102,
    eventType: 'WHATSAPP_SENT',
    outcome: 'FAILURE',
    correlationId: 'failure-correlation',
    createdAt: new Date().toISOString()
  }
];

test('all workspace pages and their filters are reachable and usable', async ({ page }) => {
  const messages = [seededMessages[0], { ...seededMessages[1], status: 'APPROVED' }];
  await installApiMocks(page, messages, { unresolvedActions, initialActivities });
  await signInLocalAccount(page);

  await expect(page.getByRole('heading', { name: 'Overview', level: 1 })).toBeVisible();
  const navigation = page.getByRole('navigation', { name: 'Workspace' });
  await page.getByRole('button', { name: /Review messages/ }).click();
  await expect(navigation.getByRole('button', { name: /Approval inbox/ })).toHaveAttribute('aria-current', 'page');
  await expect(page.getByRole('heading', { name: 'Approval inbox', level: 2 })).toBeVisible();
  await page.getByRole('group', { name: 'Filter messages' }).getByRole('button', { name: /Needs review/ }).click();
  await expect(page.getByText(seededMessages[0].messageText)).toBeVisible();
  await expect(page.getByText(seededMessages[1].messageText)).toHaveCount(0);

  await navigation.getByRole('button', { name: 'AI providers' }).click();
  await expect(page.getByRole('heading', { name: 'AI providers', level: 2 })).toBeVisible();
  await page.getByRole('group', { name: 'Filter AI providers' }).getByRole('button', { name: /Configured/ }).click();
  const providerCards = page.getByRole('region', { name: 'AI provider status' });
  await expect(providerCards.getByText('ChatGPT', { exact: true })).toBeVisible();
  await expect(providerCards.getByText('NVIDIA', { exact: true })).toBeVisible();
  await expect(providerCards.getByText('Claude', { exact: true })).toHaveCount(0);

  await navigation.getByRole('button', { name: 'Connected channels' }).click();
  await expect(page.getByRole('heading', { name: 'Connected channels', level: 2 })).toBeVisible();
  await expect(page.getByText('Meta WhatsApp', { exact: true })).toBeVisible();
  await expect(page.getByText('Twilio Voice')).toBeVisible();

  await navigation.getByRole('button', { name: /Outbound actions/ }).click();
  await expect(page.getByRole('heading', { name: 'Outbound actions', level: 2 })).toBeVisible();
  await expect(page.getByText('ACTION #501')).toBeVisible();
  await page.getByRole('group', { name: 'Filter outbound actions' }).getByRole('button', { name: /Dispatching/ }).click();
  await expect(page.getByText('ACTION #502')).toBeVisible();
  await expect(page.getByText('ACTION #501')).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Record verified outcome' })).toBeDisabled();

  await navigation.getByRole('button', { name: 'Activity report' }).click();
  await expect(page.getByRole('heading', { name: 'Activity report', level: 2 })).toBeVisible();
  await expect(page.getByRole('table', { name: 'Recent activity report' })).toContainText('message approved');
  await page.getByRole('group', { name: 'Filter activity outcomes' }).getByRole('button', { name: /Needs attention/ }).click();
  await expect(page.getByRole('table', { name: 'Recent activity report' })).toContainText('whatsapp sent');
  await expect(page.getByRole('table', { name: 'Recent activity report' })).not.toContainText('message approved');

  await navigation.getByRole('button', { name: 'Connected channels' }).click();
  await expect(page.getByText('Google Gmail', { exact: true })).toBeVisible();
  await expect(page.getByText('Microsoft Outlook', { exact: true })).toBeVisible();
  await expect(page.getByText('LinkedIn', { exact: true })).toBeVisible();
  await expect(page.getByText('Facebook Messenger', { exact: true })).toBeVisible();
  await expect(page.getByText('GitHub', { exact: true })).toBeVisible();
  await expect(page.getByText('Not integrated', { exact: true }).first()).toBeVisible();

  await navigation.getByRole('button', { name: 'Profile & account' }).click();
  await expect(page.getByRole('heading', { name: 'Profile & account', level: 2 })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Account profile' })
    .getByText('Local account', { exact: true })).toBeVisible();
  await expect(page.getByText('Not verified in local mode')).toBeVisible();
});

test('outbound actions require provider confirmation before reconciliation', async ({ page }) => {
  const state = await installApiMocks(page, seededMessages, { unresolvedActions: [unresolvedActions[0]] });
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Outbound actions/ }).click();

  const reconcileButton = page.getByRole('button', { name: 'Record verified outcome' });
  await expect(reconcileButton).toBeDisabled();
  await page.getByLabel('Verified provider outcome').selectOption('SUCCEEDED');
  await page.getByLabel('I checked the provider console and confirmed this result.').check();
  await expect(reconcileButton).toBeEnabled();
  await reconcileButton.click();

  await expect(page.locator('.action-feedback[role="status"]')).toContainText('Action #501 was recorded as SUCCEEDED');
  await expect(page.getByText('No unresolved outbound actions.')).toBeVisible();
  expect(state.reconciliations).toEqual([{ actionId: 501, outcome: 'SUCCEEDED', providerReference: null }]);
});

test('workspace navigation remains available on a narrow viewport', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await installApiMocks(page);
  await signInLocalAccount(page);

  const navigation = page.getByRole('navigation', { name: 'Workspace' });
  await expect(navigation.getByRole('button', { name: 'Profile & account' })).toBeVisible();
  await navigation.getByRole('button', { name: 'Connected channels' }).click();
  await expect(page.getByRole('heading', { name: 'Connected channels', level: 2 })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
});

test('respects reduced-motion preferences', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await installApiMocks(page);
  await signInLocalAccount(page);

  const durationInMilliseconds = await page.locator('.hero-orb').evaluate((element) => {
    const duration = getComputedStyle(element).animationDuration.split(',')[0];
    return duration.endsWith('ms') ? Number.parseFloat(duration) : Number.parseFloat(duration) * 1000;
  });
  expect(durationInMilliseconds).toBeLessThanOrEqual(0.01);
});

test('supports keyboard skip link and aria-current navigation across workspace pages', async ({ page }) => {
  await installApiMocks(page);
  await signInLocalAccount(page);

  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: 'Skip to content' })).toBeFocused();

  const inboxNav = page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: /Approval inbox/ });
  await inboxNav.focus();
  await page.keyboard.press('Enter');
  await expect(inboxNav).toHaveAttribute('aria-current', 'page');
  await expect(page.getByRole('heading', { name: 'Approval inbox', level: 2 })).toBeVisible();
});
