import { expect, test } from '@playwright/test';
import { installApiMocks, signInLocalAccount } from './fixtures.js';

test('image prompt studio supports presets, lighting, negative prompt, live preview, and edit-in-chat', async ({ page }) => {
  await installApiMocks(page, undefined, { nvidiaConfigured: false });
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();
  await page.getByRole('button', { name: 'Image prompt studio' }).click();

  // Select a preset
  await page.getByRole('button', { name: 'Product hero' }).click();
  await expect(page.getByLabel('Image subject')).toHaveValue('Sleek smart assistant device on a warm oak desk');
  await expect(page.getByLabel('Lighting & mood')).toHaveValue('Natural golden hour');

  // Add negative prompt and verify live preview updates
  await page.getByLabel('Exclude (negative prompt)').fill('blurry, watermark');
  const preview = page.getByRole('region', { name: 'Composed image prompt preview' });
  await expect(preview).toContainText('16:9 aspect ratio, Editorial photography style, Natural golden hour lighting');
  await expect(preview).toContainText('Avoid: blurry, watermark.');
  await expect(page.getByLabel('Visual frame preview')).toHaveAttribute('data-aspect', '16:9');

  // Generate button stays disabled when provider is unconfigured, while Edit in chat still works
  await expect(page.getByRole('button', { name: 'Generate image prompt' })).toBeDisabled();
  await page.getByRole('button', { name: 'Edit in chat' }).click();
  await expect(page.getByRole('textbox', { name: 'Message', exact: true }))
    .toHaveValue(/Sleek smart assistant device on a warm oak desk/);
});

test('image prompt studio submits lighting and negative prompt to configured provider and resets cleanly', async ({ page }) => {
  const consoleErrors = [];
  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      consoleErrors.push(msg.text());
    }
  });
  const state = await installApiMocks(page);
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();
  await page.getByRole('button', { name: 'Image prompt studio' }).click();

  await page.getByLabel('Image subject').fill('Futuristic glass conservatory');
  await page.getByLabel('Visual style').selectOption('Cinematic concept art');
  await page.getByLabel('Aspect ratio').selectOption('4:5');
  await page.getByLabel('Lighting & mood').selectOption('Dramatic chiaroscuro');
  await page.getByLabel('Exclude (negative prompt)').fill('text overlay');

  await page.getByRole('button', { name: 'Generate image prompt' }).click();
  await expect(page.getByText(/Reply from nvidia to: Design a production-ready image generation prompt/)).toBeVisible();
  expect(state.chatRequests).toHaveLength(1);
  expect(state.chatRequests[0].messages[0].content).toContain(
    '4:5 aspect ratio, Cinematic concept art style, Dramatic chiaroscuro lighting'
  );
  expect(state.chatRequests[0].messages[0].content).toContain('Avoid: text overlay.');

  // Reset clears any newly entered subject
  await page.getByLabel('Image subject').fill('Temporary draft');
  await page.getByRole('button', { name: 'Reset' }).click();
  await expect(page.getByLabel('Image subject')).toHaveValue('');
  expect(consoleErrors).toEqual([]);
});

test('image prompt studio generates a real image via /ai/image and offers download', async ({ page }) => {
  const state = await installApiMocks(page);
  await signInLocalAccount(page);
  await page.getByRole('navigation', { name: 'Workspace' }).getByRole('button', { name: 'AI providers' }).click();
  await page.getByRole('button', { name: 'Image prompt studio' }).click();

  await page.getByLabel('Image subject').fill('Minimalist sunlit desk');
  await page.getByRole('button', { name: 'Generate image', exact: true }).click();

  const outputRegion = page.getByRole('region', { name: 'Generated image output' });
  await expect(outputRegion).toBeVisible();
  await expect(outputRegion.locator('img')).toHaveAttribute('src', /^data:image\/png;base64,/);
  const downloadButton = outputRegion.getByRole('button', { name: 'Download image' });
  await expect(downloadButton).toBeVisible();
  const [download] = await Promise.all([
    page.waitForEvent('download'),
    downloadButton.click()
  ]);
  expect(download.suggestedFilename()).toMatch(/^nit-ai-generated-\d+\.png$/);
  expect(state.imageRequests).toHaveLength(1);
  expect(state.imageRequests[0].provider).toBe('nvidia');
});
