import { test, expect, Page } from '@playwright/test';
import { login } from './helpers/auth';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';
import { ensureFxRates } from './helpers/fxRates';

const ROOT = path.join(__dirname, '..');
const FLEX = path.join(ROOT, 'sample_data', 'OpenPositionsFlexMyFInAppv1_sanitised.csv');
const ACT = path.join(ROOT, 'data', 'portfolio_ibkr_valid_2026-11-30.csv');
const BAD_NUM = path.join(ROOT, 'data', 'portfolio_ibkr_invalid_bad_number.csv');
const MISSING_COL = path.join(ROOT, 'data', 'portfolio_ibkr_invalid_missing_column.csv');
const NO_OPEN = path.join(ROOT, 'data', 'portfolio_ibkr_invalid_missing_open_positions.csv');

const q = (id: string) => '[data-testid="' + id + '"]';
const HOLDING = '[data-testid="portfolio-holding-row"], [data-testid="portfolio-row-fx-fallback"]';

function clearIbkrSnapshots(): void {
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  if (!fs.existsSync(dataDir)) return;
  fs.readdirSync(dataDir)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f))
    .forEach(f => fs.unlinkSync(path.join(dataDir, f)));
}

async function reupload(page: Page, file: string) {
  await page.setInputFiles(q('import-file-input'), file);
  await page.click(q('import-upload-button'));
}

async function upload(page: Page, file: string) {
  await page.goto('/import');
  await reupload(page, file);
}

test.describe('Import page (#20)', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    await login(page);
  });

  test('1 Nav link navigates to /import; only Portfolio selectable', async ({ page }) => {
    await page.goto('/dashboard');
    await page.click(q('nav-import-link'));
    await page.waitForURL(/\/import/);
    await expect(page.locator(q('import-datatype-select') + ' option')).toHaveText(['Portfolio', 'Trades', 'Accounts']); // Trades added by #21, Accounts by #22
  });

  test('2 Flex happy path, then 3 re-import replaces', async ({ page }) => {
    await upload(page, FLEX);
    await expect(page.locator(q('import-format-name'))).toContainText('IBKR Flex Query');
    await expect(page.locator(q('import-asof-date'))).toContainText('2026-12-04');
    await expect(page.locator(q('import-row-count'))).toContainText('18');
    await expect(page.locator(q('import-error-list'))).toHaveCount(0);
    await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/portfolio/);
    await expect(page.locator(HOLDING)).toHaveCount(18);

    await upload(page, FLEX);
    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/portfolio/);
    await expect(page.locator(HOLDING)).toHaveCount(18);
  });

  test('4 Activity Statement happy path', async ({ page }) => {
    await upload(page, ACT);
    await expect(page.locator(q('import-format-name'))).toContainText('IBKR Activity Statement');
    await expect(page.locator(q('import-asof-date'))).toContainText('2026-11-30');
    await expect(page.locator(q('import-row-count'))).toContainText('5');
    await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/portfolio/);
    await expect(page.locator(HOLDING)).toHaveCount(5);
  });

  test('5 Bad number highlights row and disables Confirm', async ({ page }) => {
    await upload(page, BAD_NUM);
    await expect(page.locator('.import-row--error').first()).toBeVisible();
    const err = page.locator(q('import-error-list') + ' li').first();
    await expect(err).toContainText('Quantity');
    await expect(err).toContainText('Not a number');
    await expect(err).toContainText(/Row \d+/);
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('6 Missing column error on row 1', async ({ page }) => {
    await upload(page, MISSING_COL);
    await expect(page.locator(q('import-error-1-Unrealized P&L'))).toContainText('Required column missing');
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('7 Unrecognised format shows supported formats, no preview', async ({ page }) => {
    await upload(page, NO_OPEN);
    const err = page.locator(q('import-format-error'));
    await expect(err).toContainText('IBKR Flex Query');
    await expect(err).toContainText('IBKR Activity Statement');
    await expect(page.locator(q('import-preview'))).toHaveCount(0);
  });

  test('8 Recovery: valid upload clears errors', async ({ page }) => {
    await upload(page, BAD_NUM);
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
    await reupload(page, ACT);
    await expect(page.locator(q('import-error-list'))).toHaveCount(0);
    await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
  });

  test('9 Portfolio page has no upload widget', async ({ page }) => {
    await page.goto('/portfolio');
    await expect(page.locator(q('portfolio-upload-input'))).toHaveCount(0);
    await expect(page.locator(q('portfolio-upload-section'))).toHaveCount(0);
  });
});

test.beforeAll(() => ensureFxRates());
