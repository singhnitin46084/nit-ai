import { expect, test } from '@playwright/test';

const authDomain = 'nitai-e2e.us.auth0.com';
const socialConnections = [
  ['Google', 'google-oauth2'],
  ['Microsoft', 'windowslive'],
  ['LinkedIn', 'linkedin'],
  ['GitHub', 'github'],
  ['Facebook', 'facebook']
];

test('offers five Auth0 social connections plus email sign-in and registration', async ({ page }) => {
  const authorizationUrls = [];
  await page.context().route(`https://${authDomain}/**`, async (route) => {
    const url = new URL(route.request().url());
    if (url.pathname === '/.well-known/openid-configuration') {
      return route.fulfill({
        json: {
          issuer: `https://${authDomain}/`,
          authorization_endpoint: `https://${authDomain}/authorize`,
          token_endpoint: `https://${authDomain}/oauth/token`,
          userinfo_endpoint: `https://${authDomain}/userinfo`,
          jwks_uri: `https://${authDomain}/.well-known/jwks.json`,
          response_types_supported: ['code', 'id_token'],
          subject_types_supported: ['public'],
          id_token_signing_alg_values_supported: ['RS256'],
          token_endpoint_auth_methods_supported: ['client_secret_post'],
          code_challenge_methods_supported: ['S256']
        }
      });
    }
    if (url.pathname === '/authorize') {
      if (url.searchParams.get('prompt') !== 'none') {
        authorizationUrls.push(url);
      }
      return route.fulfill({ contentType: 'text/html', body: '<title>Mock Auth0</title><p>Auth0 request intercepted</p>' });
    }
    return route.fulfill({ status: 200, json: {} });
  });

  async function openLoginPage() {
    const loginPage = await page.context().newPage();
    await loginPage.goto('/');
    await expect(loginPage.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
    return loginPage;
  }

  for (const [label, connection] of socialConnections) {
    const loginPage = await openLoginPage();
    const initialRequestCount = authorizationUrls.length;
    await loginPage.getByRole('button', { name: `Continue with ${label}` }).click();
    await expect.poll(() => authorizationUrls.length).toBe(initialRequestCount + 1);
    expect(authorizationUrls.at(-1).searchParams.get('connection')).toBe(connection);
    await loginPage.close();
  }

  const emailPage = await openLoginPage();
  const beforeEmail = authorizationUrls.length;
  await emailPage.getByRole('button', { name: 'Continue with email' }).click();
  await expect.poll(() => authorizationUrls.length).toBe(beforeEmail + 1);
  expect(authorizationUrls.at(-1).searchParams.has('connection')).toBe(false);
  await emailPage.close();

  const signupPage = await openLoginPage();
  const beforeSignup = authorizationUrls.length;
  await signupPage.getByRole('button', { name: 'Create an account' }).click();
  await expect.poll(() => authorizationUrls.length).toBe(beforeSignup + 1);
  expect(authorizationUrls.at(-1).searchParams.get('screen_hint')).toBe('signup');
});
