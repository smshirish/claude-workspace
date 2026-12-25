import { test, expect, Page } from '@playwright/test';
import { login } from './helpers/auth';
import { importAccounts } from './helpers/importAccounts';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';

const q = (id: string) => '[data-testid="' + id + '"]';
// Finance App CSV format: stored as given, so the anonymisation mapping file is never written.
const FIXTURE = path.join(__dirname, '..', 'data', 'accounts_financeapp_valid.csv');
const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const SHOTS = path.join(__dirname, '..', '..', 'tools', 'screenshots', 'output', 'L_remove_accounts_import_link');
const BACKUP = '.e2e-aside';

const shot = (page: Page, name: string) => page.screenshot({ path: path.join(SHOTS, name), fullPage: true });

test.describe.configure({ mode: 'serial' });

test.describe('Remove Accounts import link (#28)', () => {
  test.beforeEach(async ({ page }) => login(page));
  // Every import gets its own file: accounts_<asOfDate>_<imported-at stamp>.csv (#34).
  test.afterAll(() => fs.readdirSync(DATA_DIR).filter(f => /^accounts_2026-09-30.*\.csv$/.test(f))
    .forEach(f => fs.rmSync(path.join(DATA_DIR, f), { force: true })));

  test('success banner shown and no own import link above the table', async ({ page }) => {
    await importAccounts(page, FIXTURE);
    await expect(page.locator(q('import-success-banner'))).toHaveText('Imported 2 accounts for 2026-09-30');
    await expect(page.locator(q('accounts-table'))).toBeVisible();
    await expect(page.locator(q('accounts-import-link'))).toHaveCount(0);
    await expect(page.locator('main a[href="/import"]')).toHaveCount(0);
    await shot(page, '01_accounts_after_import_no_link.png');
  });

  test('top menu Import link opens the import page', async ({ page }) => {
    await page.goto('/accounts');
    await page.click(q('nav-import-link'));
    await page.waitForURL(/\/import$/);
    await expect(page.locator(q('import-file-input'))).toBeVisible();
    await shot(page, '02_import_page_from_menu.png');
  });

  test('with no accounts, empty state keeps its Import accounts link', async ({ page }) => {
    // Move stored account files aside (not delete) and put them back afterwards.
    const files = fs.readdirSync(DATA_DIR).filter(f => /^accounts.*\.csv$/.test(f))
      .map(f => path.join(DATA_DIR, f));
    files.forEach(f => fs.renameSync(f, f + BACKUP));
    try {
      await page.goto('/accounts');
      await expect(page.locator(q('accounts-empty-state'))).toContainText('No accounts imported yet.');
      await expect(page.locator(q('accounts-import-link'))).toHaveCount(0);
      const link = page.locator(q('accounts-empty-import-link'));
      await expect(link).toHaveText('Import accounts');
      await shot(page, '03_accounts_empty_state.png');
      await link.click();
      await page.waitForURL(/\/import$/);
    } finally {
      files.forEach(f => fs.renameSync(f + BACKUP, f));
    }
  });
});
