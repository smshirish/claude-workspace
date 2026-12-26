import { test, expect, Page } from '@playwright/test';
import { login } from './helpers/auth';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';

const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const FX_FILE = path.join(DATA_DIR, 'fx-rates.json');

// Distinct rates per currency, so a row showing another currency's rate fails.
const RATES = { USD: 0.91, EUR: 1.07 };
// Symbols unique to this spec, so rows from other stored data never match.
const ROWS = [['FXUSD', RATES.USD], ['FXEUR', RATES.EUR]] as const;

const IBKR_CSV = [
  '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
  '"Open Positions","Data","FXUSD","Usd Stock","STK","USD","10","1400.00","150.00","1500.00","100.00","2026-11-30"',
  '"Open Positions","Data","FXEUR","Eur Stock","STK","EUR","5","900.00","200.00","1000.00","100.00","2026-11-30"',
  '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
  '"Trades","Data","FXUSD","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
  '"Trades","Data","FXEUR","2026-11-16 11:00:00","-2","210.00","420.00","-1.00","40.00","EUR"',
].join('\n');

const HOLDINGS_HEADERS = [
  'Symbol', 'Description', 'Asset Class', 'Currency', 'FX Rate', 'Quantity', 'Cost Basis',
  'Mark Price', 'Position Value', 'Position Value (CHF)', 'Unrealised PnL', 'Unrealised PnL (CHF)', 'Report Date', 'Platform',
];

/** Cell of the row for `symbol`, located by column header text. */
async function cell(page: Page, tableId: string, symbol: string, header: string) {
  const table = page.getByTestId(tableId);
  const index = (await table.locator('thead th').allTextContents())
    .map(h => h.trim()).indexOf(header);
  expect(index, `column ${header}`).toBeGreaterThanOrEqual(0);
  return table.locator('tbody tr').filter({ hasText: symbol }).locator('td').nth(index);
}

test.describe('#29 — FX Rate and Platform columns', () => {
  let originalRates: Buffer | null = null;

  test.beforeAll(() => {
    originalRates = fs.existsSync(FX_FILE) ? fs.readFileSync(FX_FILE) : null;
    fs.mkdirSync(DATA_DIR, { recursive: true });
    fs.writeFileSync(FX_FILE, JSON.stringify(RATES));
  });

  test.afterAll(() => {
    if (originalRates) fs.writeFileSync(FX_FILE, originalRates);
    else fs.rmSync(FX_FILE, { force: true });
  });

  test.beforeEach(async ({ page }) => {
    await login(page);
    await page.goto('/import');
    await page.setInputFiles('[data-testid="import-file-input"]', {
      name: 'ibkr-activity.csv', mimeType: 'text/csv', buffer: Buffer.from(IBKR_CSV),
    });
    await page.click('[data-testid="import-upload-button"]');
    await page.click('[data-testid="import-confirm-button"]');
    await page.waitForURL(/\/portfolio/);
  });

  test('positions table has the expected columns in order, Platform last', async ({ page }) => {
    const headers = page.getByTestId('portfolio-holdings-table').locator('thead th');
    await expect(headers).toHaveText(HOLDINGS_HEADERS);
  });

  test('subtotals line up with the column they sum', async ({ page }) => {
    for (const [table, header] of [['holdings', 'Position Value (CHF)'], ['pnl', 'Realised PnL (CHF)']]) {
      const head = await page.getByTestId(`portfolio-${table}-table`)
        .locator('thead th').filter({ hasText: header }).boundingBox();
      const total = await page.getByTestId(`portfolio-${table}-subtotal`).locator('td.num').boundingBox();
      expect(total!.x, header).toBeCloseTo(head!.x, 0);
      expect(total!.width, header).toBeCloseTo(head!.width, 0);
    }
  });

  test('each position row shows its currency rate and platform IBKR', async ({ page }) => {
    for (const [symbol, rate] of ROWS) {
      const fx = await cell(page, 'portfolio-holdings-table', symbol, 'FX Rate');
      expect(Number(await fx.innerText())).toBe(rate);
      await expect(await cell(page, 'portfolio-holdings-table', symbol, 'Platform')).toHaveText('IBKR');
    }
  });

  test('each realised P&L row shows its currency rate, formatted as in positions', async ({ page }) => {
    for (const [symbol, rate] of ROWS) {
      const pnl = await cell(page, 'portfolio-pnl-table', symbol, 'FX Rate');
      expect(Number(await pnl.innerText())).toBe(rate);
      const holding = await cell(page, 'portfolio-holdings-table', symbol, 'FX Rate');
      await expect(pnl).toHaveText(await holding.innerText());
    }
  });
});
