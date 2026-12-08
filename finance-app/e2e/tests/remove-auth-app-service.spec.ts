import { test, expect } from '@playwright/test';
import { join } from 'path';
import { login } from './helpers/auth';

// #30: login behaviour is unchanged after removing AuthenticationApplicationService.

const SHOTS = join(__dirname, '..', '..', 'tools', 'screenshots', 'output', 'N_remove_auth_app_service');

test.describe('Remove AuthenticationApplicationService', () => {
  test('valid credentials open the dashboard', async ({ page }) => {
    await login(page);
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.locator('[data-testid="nav-dashboard-link"]')).toBeVisible();
    await page.screenshot({ path: join(SHOTS, '01_dashboard_after_login.png'), fullPage: true });
  });

  test('wrong credentials show the login error', async ({ page }) => {
    await page.goto('/login');
    await page.fill('input[name="username"]', 'admin');
    await page.fill('input[name="password"]', 'definitely-wrong-password');
    await page.click('button[type="submit"]');
    await expect(page).toHaveURL(/\/login\?error$/);
    await expect(page.locator('.alert-error')).toHaveText('Invalid username or password.');
    await page.screenshot({ path: join(SHOTS, '02_login_error.png'), fullPage: true });
  });
});
