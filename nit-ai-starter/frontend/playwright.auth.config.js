import { defineConfig } from '@playwright/test';

const authDomain = 'nitai-e2e.us.auth0.com';

export default defineConfig({
  testDir: './tests/auth',
  fullyParallel: true,
  reporter: 'list',
  use: {
    baseURL: 'http://127.0.0.1:5174',
    browserName: 'chromium',
    headless: true
  },
  webServer: {
    command: 'npm run dev -- --host 127.0.0.1 --port 5174 --strictPort --bypass-lock',
    url: 'http://127.0.0.1:5174',
    reuseExistingServer: !process.env.CI,
    timeout: 60_000,
    env: {
      ...process.env,
      VITE_AUTH0_DOMAIN: authDomain,
      VITE_AUTH0_CLIENT_ID: 'e2e-public-client-id',
      VITE_AUTH0_AUDIENCE: 'https://nitai-api.e2e'
    }
  }
});
