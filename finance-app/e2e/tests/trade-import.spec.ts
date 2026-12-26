import { test, expect, Page } from '@playwright/test';
import { login } from './helpers/auth';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';

const ROOT = path.join(__dirname, '..');
const D = (f: string) => path.join(ROOT, 'data', f);
// Small extract of the full sample; IbkrFlexTradesPluginTest reads the full file.
const SAMPLE = D('trades_flex_sample_small.csv');
const FLEX_PF = path.join(ROOT, 'sample_data', 'OpenPositionsFlexMyFInAppv1_sanitised.csv');
const ACT = D('portfolio_ibkr_valid_2026-11-30.csv');
const SMALL = D('trades_flex_valid_small.csv');

const q = (id: string) => '[data-testid="' + id + '"]';
const PNL = '[data-testid="portfolio-pnl-table"] [data-testid="portfolio-pnl-row"], ' +
  '[data-testid="portfolio-pnl-table"] [data-testid="portfolio-row-fx-fallback"]';
const HOLDING = '[data-testid="portfolio-holding-row"]';

function clean(): void {
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  if (!fs.existsSync(dataDir)) return;
  fs.readdirSync(dataDir)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f) || f === 'trades.csv')
    .forEach(f => fs.unlinkSync(path.join(dataDir, f)));
}

async function upload(page: Page, file: string, type: 'PORTFOLIO' | 'TRADES') {
  await page.goto('/import');
  await page.selectOption(q('import-datatype-select'), type);
  await page.setInputFiles(q('import-file-input'), file);
  await page.click(q('import-upload-button'));
  // The page streams: Confirm comes after the preview table, so wait for all of it.
  await page.waitForURL('**/import/preview', { waitUntil: 'load' });
}

async function importAndConfirm(page: Page, file: string, type: 'PORTFOLIO' | 'TRADES') {
  await upload(page, file, type);
  await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
  await page.click(q('import-confirm-button'));
  await page.waitForURL(/\/portfolio/);
}

test.describe('Trade import (#21)', () => {
  test.beforeEach(async ({ page }) => {
    clean();
    await login(page);
  });

  test('0 Trades option is offered', async ({ page }) => {
    await page.goto('/import');
    await expect(page.locator(q('import-datatype-select') + ' option')).toHaveText(['Portfolio', 'Trades', 'Accounts']); // Accounts added by #22
  });

  test('1-3 sample preview, confirm, re-import replaces', async ({ page }) => {
    await upload(page, SAMPLE, 'TRADES');
    await expect(page.locator(q('import-format-name'))).toContainText('IBKR Flex Query Trades');
    await expect(page.locator(q('import-asof-date'))).toContainText('2026-12-04');
    await expect(page.locator(q('import-date-range'))).toContainText('2026-01-05 to 2026-12-04');
    await expect(page.locator(q('import-row-count'))).toHaveText('20');
    await expect(page.locator(q('import-error-list'))).toHaveCount(0);
    await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/portfolio/);
    await expect(page.locator(PNL)).toHaveCount(20);

    await importAndConfirm(page, SAMPLE, 'TRADES');
    await expect(page.locator(PNL)).toHaveCount(20);
  });

  test('4a trades import leaves holdings unchanged', async ({ page }) => {
    await importAndConfirm(page, FLEX_PF, 'PORTFOLIO');
    const holdings = await page.locator(HOLDING).count();
    await importAndConfirm(page, SMALL, 'TRADES');
    await expect(page.locator(HOLDING)).toHaveCount(holdings);
  });

  test('4b flex portfolio import leaves trades unchanged', async ({ page }) => {
    await importAndConfirm(page, SMALL, 'TRADES');
    await expect(page.locator(PNL)).toHaveCount(3);
    await importAndConfirm(page, FLEX_PF, 'PORTFOLIO');
    await expect(page.locator(PNL)).toHaveCount(3);
  });

  const invalid: [string, string, RegExp][] = [
    ['bad number', 'trades_flex_invalid_bad_number.csv', /^import-error-2-Proceeds$/],
    ['bad date', 'trades_flex_invalid_bad_datetime.csv', /^import-error-2-Date\/Time$/],
    ['missing value', 'trades_flex_invalid_missing_value.csv', /^import-error-2-/],
  ];
  for (const [name, file, re] of invalid) {
    test('5 invalid: ' + name, async ({ page }) => {
      await upload(page, D(file), 'TRADES');
      await expect(page.locator('[data-testid^="import-error-"]:not([data-testid="import-error-list"])').first()).toBeVisible();
      const ids = await page.locator('[data-testid^="import-error-"]').evaluateAll(
        els => els.map(e => e.getAttribute('data-testid') as string));
      expect(ids.some(i => re.test(i))).toBeTruthy();
      await expect(page.locator('.import-row--error').first()).toBeVisible();
      await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
      await page.goto('/portfolio');
      await expect(page.locator(q('portfolio-pnl-empty'))).toBeVisible();
    });
  }

  test('6 multiple errors all shown', async ({ page }) => {
    await upload(page, D('trades_flex_invalid_multiple.csv'), 'TRADES');
    await expect(page.locator(q('import-error-2-Proceeds'))).toBeVisible();
    await expect(page.locator(q('import-error-3-Date/Time'))).toBeVisible();
    await expect(page.locator('[data-testid^="import-error-4-"]').first()).toBeVisible();
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('7 header only: No trades found', async ({ page }) => {
    await upload(page, D('trades_flex_header_only.csv'), 'TRADES');
    await expect(page.locator(q('import-preview'))).toContainText('No trades found');
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('7a trade id errors', async ({ page }) => {
    await upload(page, D('trades_flex_invalid_trade_id.csv'), 'TRADES');
    await expect(page.locator(q('import-error-2-Trade ID'))).toBeVisible();
    await expect(page.locator(q('import-error-4-Trade ID'))).toBeVisible();
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('7a trade id column in preview', async ({ page }) => {
    await upload(page, SMALL, 'TRADES');
    await expect(page.locator(q('import-preview-table'))).toContainText('Trade ID');
  });

  test('7b activity statement feeds trades, idempotent', async ({ page }) => {
    await importAndConfirm(page, ACT, 'PORTFOLIO');
    const n = await page.locator(PNL).count();
    expect(n).toBeGreaterThan(0);
    await importAndConfirm(page, ACT, 'PORTFOLIO');
    await expect(page.locator(PNL)).toHaveCount(n);
  });

  test('7c activity statement dedupes against flex trades', async ({ page }) => {
    await importAndConfirm(page, SMALL, 'TRADES');
    await expect(page.locator(PNL)).toHaveCount(3);
    await importAndConfirm(page, D('portfolio_ibkr_dedupe.csv'), 'PORTFOLIO');
    await expect(page.locator(PNL)).toHaveCount(4);
  });

  test('8 wrong type shows format error', async ({ page }) => {
    await upload(page, ACT, 'TRADES');
    await expect(page.locator(q('import-format-error'))).toContainText('IBKR Flex Query Trades');
    await upload(page, SAMPLE, 'PORTFOLIO');
    await expect(page.locator(q('import-format-error'))).toContainText('IBKR');
  });
});
