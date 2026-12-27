import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('rejects invalid credentials, then creates a database-backed local account', async ({ page }) => {
  const state = await installApiMocks(page);
  await page.goto('/');

  const username = `new-${Date.now()}`;
  const password = `browser-test-${Date.now()}-pass`;
  await page.getByLabel('Username').fill(username);
  await page.getByLabel('Password').fill('wrong-test-password');
  await page.locator('.local-login-form').getByRole('button', { name: 'Sign in', exact: true }).click();

  await expect(page.getByRole('alert')).toContainText('The username or password is incorrect.');
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toHaveCount(0);

  await page.getByRole('button', { name: 'Create an account', exact: true }).click();
  await page.getByLabel('Name', { exact: true }).fill('New Local User');
  await page.getByLabel('Username').fill(username);
  await page.getByLabel('Password').fill(password);
  await page.locator('.local-login-form').getByRole('button', { name: 'Create account', exact: true }).click();
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toBeVisible();
  expect(state.loginAttempts).toEqual([username]);
  expect(state.registrationAttempts).toEqual([username]);
});

test('restores the local session, logs out, then allows signing back in', async ({ page }) => {
  const state = await installApiMocks(page);
  const account = await signInLocalAccount(page);

  await expect(page.getByText(account.displayName)).toBeVisible();
  await page.reload();
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toBeVisible();

  await page.getByRole('button', { name: 'Sign out' }).first().click();
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  expect(state.logoutCount).toBe(1);
  expect(await page.evaluate(() => sessionStorage.getItem('nit-ai:local-access-token'))).toBeNull();

  await page.getByLabel('Username').fill(account.username);
  await page.getByLabel('Password').fill(account.password);
  await page.locator('.local-login-form').getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toBeVisible();
});

test('shows all five social options with honest local configuration state', async ({ page }) => {
  await installApiMocks(page);
  await page.goto('/');
  const socialButtons = page.getByRole('group', { name: 'Social sign-in options' });
  await expect(socialButtons.getByRole('button')).toHaveCount(5);
  await expect(socialButtons.getByRole('button').first()).toBeDisabled();
  await expect(page.getByText(/Social sign-in uses Auth0/)).toBeVisible();
});

test('supports mode tabs, password visibility toggle, strength feedback, and duplicate username handling', async ({ page }) => {
  const state = await installApiMocks(page);
  await page.goto('/');

  // Switch to signup via top mode tab
  await page.getByRole('tablist', { name: 'Account access mode' }).getByRole('tab', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Create your account' })).toBeVisible();

  const passwordInput = page.getByLabel('Password');
  await expect(passwordInput).toHaveAttribute('type', 'password');
  await page.getByRole('button', { name: 'Show' }).click();
  await expect(passwordInput).toHaveAttribute('type', 'text');

  await passwordInput.fill('short');
  await expect(page.getByText('Use at least 12 characters (5/12).')).toBeVisible();
  await passwordInput.fill('StrongPass-2026!');
  await expect(page.getByText('Length requirement met (12+ characters).')).toBeVisible();

  const username = `reg-${Date.now()}`;
  await page.getByLabel('Name', { exact: true }).fill('Registration UX User');
  await page.getByLabel('Username').fill(username);
  await page.locator('.local-login-form').getByRole('button', { name: 'Create account', exact: true }).click();
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toBeVisible();

  // Sign out and attempt duplicate registration -> 409 conflict alert
  await page.getByRole('button', { name: 'Sign out' }).first().click();
  await page.getByRole('tablist', { name: 'Account access mode' }).getByRole('tab', { name: 'Create account' }).click();
  await page.getByLabel('Name', { exact: true }).fill('Duplicate User');
  await page.getByLabel('Username').fill(username);
  await page.getByLabel('Password').fill('AnotherStrong-2026!');
  await page.locator('.local-login-form').getByRole('button', { name: 'Create account', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('An account already exists for this username.');
  expect(state.registrationAttempts).toEqual([username, username]);
});

test('resets local account password after verifying current password and rejects old password', async ({ page }) => {
  await installApiMocks(page);
  const account = await signInLocalAccount(page);

  await page.getByRole('button', { name: 'Sign out' }).first().click();
  await page.getByRole('button', { name: 'Reset password', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Reset your password' })).toBeVisible();

  await page.getByLabel('Username').fill(account.username);
  await page.getByLabel('Current password').fill('wrong-current-pass');
  await page.getByLabel('New password').fill('UpdatedStrong-2026!');
  await page.locator('.local-login-form').getByRole('button', { name: 'Reset password', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('The username or current password is incorrect.');

  await page.getByLabel('Current password').fill(account.password);
  await page.locator('.local-login-form').getByRole('button', { name: 'Reset password', exact: true }).click();
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toBeVisible();

  await page.getByRole('button', { name: 'Sign out' }).first().click();
  await page.getByLabel('Username').fill(account.username);
  await page.getByLabel('Password').fill('UpdatedStrong-2026!');
  await page.locator('.local-login-form').getByRole('button', { name: 'Sign in', exact: true }).click();
  await expect(page.getByRole('navigation', { name: 'Workspace' })).toBeVisible();
});
