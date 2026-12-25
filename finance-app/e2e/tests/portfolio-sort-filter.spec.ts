import { test, expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';
import { login } from './helpers/auth';

// B-37: sort, filter and stale-data warning on the IBKR holdings table

const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');

/** Local date in ISO format, `days` before today. */
function daysAgo(days: number): string {
  const d = new Date();
  d.setDate(d.getDate() - days);
  return [d.getFullYear(), d.getMonth() + 1, d.getDate()].map(n => String(n).padStart(2, '0')).join('-');
}

function ibkrCsv(date: string): string {
  return [
    '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
    `"Open Positions","Data","SONY","Sony","STK","JPY","10","9000","1000","10000","1000","${date}"`,
    `"Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1400","150","1500","100","${date}"`,
    `"Open Positions","Data","VT","World ETF","ETF","USD","20","2500","100","2000","-500","${date}"`,
    '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
    '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
  ].join('\n');
}

async function importHoldings(page: Page, date: string): Promise<void> {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  fs.readdirSync(DATA_DIR)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f) || f === 'trades.csv')
    .forEach(f => fs.unlinkSync(path.join(DATA_DIR, f)));
  await login(page);
  await page.goto('/import');
  await page.setInputFiles('[data-testid="import-file-input"]',
    { name: 'ibkr.csv', mimeType: 'text/csv', buffer: Buffer.from(ibkrCsv(date)) });
  await page.click('[data-testid="import-upload-button"]');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForURL(/\/portfolio/);
}

const symbols = (page: Page) => page.locator('[data-testid="portfolio-holdings-table"] tbody tr td:first-child');
const FX_FILE = path.join(DATA_DIR, 'fx-rates.json');
let savedFxRates: string | null = null;

test.beforeAll(() => {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  savedFxRates = fs.existsSync(FX_FILE) ? fs.readFileSync(FX_FILE, 'utf-8') : null;
  fs.writeFileSync(FX_FILE, JSON.stringify({ USD: 0.90, EUR: 1.05, JPY: 0.006 }), 'utf-8');
});

test.afterAll(() => {
  if (savedFxRates === null) fs.unlinkSync(FX_FILE);
  else fs.writeFileSync(FX_FILE, savedFxRates, 'utf-8');
});

test('Sorting toggles direction and orders mixed currencies by CHF value', async ({ page }) => {
  await importHoldings(page, daysAgo(0));
  await expect(symbols(page)).toHaveText(['SONY', 'AAPL', 'VT']);

  await page.click('[data-testid="sort-symbol"]');
  await expect(symbols(page)).toHaveText(['AAPL', 'SONY', 'VT']);
  await expect(page.getByTestId('sort-symbol')).toContainText('↑');

  await page.click('[data-testid="sort-symbol"]');
  await expect(symbols(page)).toHaveText(['VT', 'SONY', 'AAPL']);
  await expect(page.getByTestId('sort-symbol')).toContainText('↓');

  // CHF: SONY 60, AAPL 1350, VT 1800
  await page.click('[data-testid="sort-positionValue"]');
  await expect(symbols(page)).toHaveText(['SONY', 'AAPL', 'VT']);
  // CHF: VT -450, SONY 6, AAPL 90
  await page.click('[data-testid="sort-unrealisedPnl"]');
  await expect(symbols(page)).toHaveText(['VT', 'SONY', 'AAPL']);
});

test('Filter narrows holdings and subtotal, keeps grand total and sort, and can be cleared', async ({ page }) => {
  await importHoldings(page, daysAgo(0));
  const grandTotal = await page.getByTestId('portfolio-grand-total').innerText();
  await page.click('[data-testid="sort-symbol"]');

  await page.fill('[data-testid="portfolio-filter-assetClass-input"]', 'stk');
  await page.click('[data-testid="portfolio-filter-submit-button"]');
  await expect(symbols(page)).toHaveText(['AAPL', 'SONY']);
  await expect(page.getByTestId('portfolio-holdings-subtotal')).toContainText("1'410.00");
  expect(await page.getByTestId('portfolio-grand-total').innerText()).toBe(grandTotal);

  await page.click('[data-testid="sort-symbol"]');
  await expect(symbols(page)).toHaveText(['SONY', 'AAPL']);

  await page.fill('[data-testid="portfolio-filter-symbol-input"]', 'zzz');
  await page.click('[data-testid="portfolio-filter-submit-button"]');
  await expect(page.getByTestId('portfolio-holdings-no-match')).toBeVisible();

  await page.click('[data-testid="portfolio-filter-clear-link"]');
  await expect(symbols(page)).toHaveText(['VT', 'SONY', 'AAPL']);
});

test('Stale warning shows for an old report and not for a recent one', async ({ page }) => {
  await importHoldings(page, daysAgo(20));
  await expect(page.getByTestId('portfolio-stale-warning')).toBeVisible();

  await importHoldings(page, daysAgo(10));
  await expect(page.getByTestId('portfolio-holdings-table')).toBeVisible();
  await expect(page.getByTestId('portfolio-stale-warning')).toHaveCount(0);
});
