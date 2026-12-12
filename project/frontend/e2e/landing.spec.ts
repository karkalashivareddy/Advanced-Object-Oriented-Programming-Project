import { expect, test } from '@playwright/test';


async function expectNoPageOverflow(page: import('@playwright/test').Page, label: string) {
  const widths = await page.evaluate(() => ({
    documentWidth: document.documentElement.scrollWidth,
    viewportWidth: document.documentElement.clientWidth,
    bodyWidth: document.body.scrollWidth,
  }));

  expect(widths.documentWidth, `${label}: document overflow`).toBeLessThanOrEqual(widths.viewportWidth);
  expect(widths.bodyWidth, `${label}: body overflow`).toBeLessThanOrEqual(widths.viewportWidth);
}


test('landing page tells the donor-to-delivery story on desktop', async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto('/');

  await expect(page.getByRole('heading', { level: 1 })).toHaveText(/Every\s+Drop\s+Has\s+a\s+Destination\./i);
  await expect(page.getByRole('group', { name: 'Donor to delivery journey' }).locator('li'))
    .toHaveCount(6);
  for (const stage of ['Donate', 'Screen', 'Store', 'Request', 'Reserve', 'Deliver']) {
    await expect(page.getByRole('heading', { name: stage, exact: true })).toBeVisible();
  }
  await expect(page.getByRole('img', { name: /Illustrative blood vessel/i })).toBeVisible();
  expect(await page.locator('animateMotion').count()).toBe(0);
  const pageEntranceAnimations = await page.locator('.page-enter, .ll-enter').evaluateAll((nodes) =>
    nodes.map((node) => getComputedStyle(node).animationName),
  );
  expect(pageEntranceAnimations.every((animation) => animation === 'none')).toBe(true);
  const ambientAnimations = await page.locator('.cell-field__cell, .landing-ambient__wash, .landing-ambient__thread')
    .evaluateAll((nodes) => nodes.map((node) => getComputedStyle(node).animationName));
  expect(ambientAnimations.every((animation) => animation === 'none')).toBe(true);
  await expect(page.getByText(/Visual story only · not live supply data/i)).toBeVisible();

  const primary = page.getByRole('link', { name: /Become a donor/i }).first();
  const signIn = page.getByRole('link', { name: /Find Blood/i }).first();
  await expect(primary).toHaveAttribute('href', '/register');
  await expect(signIn).toHaveAttribute('href', '/login');

  await expectNoPageOverflow(page, 'landing desktop');
  await page.screenshot({ path: testInfo.outputPath('landing-after-desktop.png'), fullPage: true });
});

test('landing page remains readable and contained on mobile', async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/');

  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Open menu' })).toBeVisible();
  await page.getByRole('button', { name: 'Open menu' }).click();
  await expect(page.getByRole('navigation', { name: 'Mobile navigation' })).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('button', { name: 'Open menu' })).toBeVisible();

  await expectNoPageOverflow(page, 'landing mobile');
  await page.screenshot({ path: testInfo.outputPath('landing-after-mobile.png'), fullPage: true });
});

test('reduced motion removes cell motion and the red flow effect stays absent', async ({ page }, testInfo) => {
  await page.emulateMedia({ reducedMotion: 'reduce' });
  await page.goto('/');

  await expect(page.getByRole('img', { name: /Illustrative blood vessel/i })).toBeVisible();
  expect(await page.locator('animateMotion').count()).toBe(0);
  expect(await page.locator('.bloodstream-visual__flow').count()).toBe(0);
  await expect(page.locator('.lifeline-path__trace').first()).toHaveCSS('animation-name', 'none');
  await page.screenshot({ path: testInfo.outputPath('landing-after-reduced-motion.png'), fullPage: true });
});

test('route changes have no loading overlays or transition animations', async ({ page }) => {
  await page.goto('/');
  await expect(page.locator('.top-progress, .blood-wipe, .scroll-progress')).toHaveCount(0);
  await expect(page.locator('.route-transition')).toHaveCount(0);
  await page.getByRole('link', { name: /Find Blood/i }).first().click();
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.locator('.top-progress, .blood-wipe, .scroll-progress, .route-transition')).toHaveCount(0);
});

test('keyboard users can skip the landing navigation', async ({ page }) => {
  await page.goto('/');
  await page.keyboard.press('Tab');

  const skip = page.getByRole('link', { name: 'Skip to content' });
  await expect(skip).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page).toHaveURL(/#main-content$/);
});
