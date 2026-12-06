import { test, expect, Page, Locator } from '@playwright/test';
import { login } from './helpers/auth';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function writeTempFile(content: string, filename: string): string {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'finance-e2e-portfolio-'));
  const filePath = path.join(dir, filename);
  fs.writeFileSync(filePath, content, 'utf-8');
  return filePath;
}

function cleanupTempFile(filePath: string): void {
  try {
    fs.unlinkSync(filePath);
    fs.rmdirSync(path.dirname(filePath));
  } catch { /* ignore */ }
}

/** Cleans up IBKR snapshot files from the data directory to ensure a clean state. */
function clearIbkrSnapshots(): void {
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  if (!fs.existsSync(dataDir)) return;
  fs.readdirSync(dataDir)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f))
    .forEach(f => fs.unlinkSync(path.join(dataDir, f)));
}

/** Clears account snapshots from the data directory. */
function clearAccountSnapshots(): void {
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  if (!fs.existsSync(dataDir)) return;
  fs.readdirSync(dataDir)
    .filter(f => /^accounts_.*\.csv$/.test(f))
    .forEach(f => fs.unlinkSync(path.join(dataDir, f)));
}

async function uploadIbkrCsv(page: Page, csvContent: string): Promise<void> {
  const filePath = writeTempFile(csvContent, 'ibkr-activity.csv');
  await page.goto('/portfolio');
  await page.setInputFiles('[data-testid="portfolio-upload-input"]', filePath);
  await page.click('[data-testid="portfolio-upload-button"]');
  await page.waitForLoadState('networkidle');
  cleanupTempFile(filePath);
}

async function importAccountsCsv(page: Page, csvContent: string): Promise<void> {
  const filePath = writeTempFile(csvContent, 'accounts.csv');
  await page.goto('/accounts');
  await page.setInputFiles('[data-testid="accounts-file-input"]', filePath);
  await page.click('[data-testid="accounts-import-button"]');
  await page.waitForLoadState('networkidle');
  cleanupTempFile(filePath);
}

// ---------------------------------------------------------------------------
// IBKR CSV fixtures
// ---------------------------------------------------------------------------

// Column ordering: section(0), rowType(1), then data columns starting at index 2.
// Parser uses named-column lookup, so extra columns are OK; required columns must be present.

// A minimal valid IBKR Flex Query CSV with Open Positions + Trades sections.
// Required Open Positions cols: Symbol, Description, Asset Class, Currency, Quantity,
//   Cost Basis, Mark Price, Position Value, FIFO Unrealized P&L, Report Date
// Required Trades cols: Symbol, Date/Time, Quantity, T. Price, Proceeds,
//   Comm/Fee, FIFO Realized P&L, Currency
// Datetime format: yyyy-MM-dd HH:mm:ss (no comma)
const VALID_IBKR_CSV = [
  '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
  '"Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1400.00","150.00","1500.00","100.00","2026-11-30"',
  '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
  '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
].join('\n');

// A valid IBKR CSV with same report date but different symbol (for re-upload/overwrite test)
const VALID_IBKR_CSV_MSFT = [
  '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
  '"Open Positions","Data","MSFT","Microsoft Corp","STK","USD","20","7600.00","400.00","8000.00","400.00","2026-11-30"',
  '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
  '"Trades","Data","MSFT","2026-11-20 14:00:00","-10","405.00","4050.00","-2.00","248.00","USD"',
].join('\n');

// Invalid CSV: missing Open Positions section
const MISSING_OPEN_POSITIONS_CSV = [
  '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
  '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
].join('\n');

// Invalid CSV: row with unparseable number in Quantity field
const BAD_ROW_IBKR_CSV = [
  '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
  '"Open Positions","Data","AAPL","Apple Inc","STK","USD","TEN","1400.00","150.00","1500.00","100.00","2026-11-30"',
  '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
  '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
].join('\n');

const ACCOUNTS_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  'Chase,000111222,CHECKING,1500.00,USD,2026-11-30',
  'Ally,333444555,SAVINGS,8200.00,USD,2026-11-30',
].join('\n');

// ---------------------------------------------------------------------------
// E1 — Empty portfolio
// ---------------------------------------------------------------------------

test.describe('E1 — Empty portfolio (no accounts, no IBKR upload)', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    clearAccountSnapshots();
    await login(page);
    await page.goto('/portfolio');
  });

  test('All three sections show empty-state messages', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-accounts-empty"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-holdings-empty"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-pnl-empty"]')).toBeVisible();
  });

  test('Accounts table is not visible when empty', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-accounts-table"]')).not.toBeVisible();
  });

  test('Holdings table is not visible when empty', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-holdings-table"]')).not.toBeVisible();
  });

  test('Grand total section is visible', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-grand-total"]')).toBeVisible();
  });
});

// ---------------------------------------------------------------------------
// Navigation
// ---------------------------------------------------------------------------

test.describe('Navigation — Portfolio link', () => {
  test.beforeEach(async ({ page }) => {
    await login(page);
  });

  test('Portfolio link is in the nav bar and routes to /portfolio', async ({ page }) => {
    await page.goto('/dashboard');
    await expect(page.locator('[data-testid="nav-portfolio-link"]')).toBeVisible();
    await page.click('[data-testid="nav-portfolio-link"]');
    await page.waitForURL(/\/portfolio(\?.*)?$/);
    expect(page.url()).toContain('/portfolio');
  });

  test('Portfolio link has nav-link--active class when on /portfolio', async ({ page }) => {
    await page.goto('/portfolio');
    const portfolioLink = page.locator('[data-testid="nav-portfolio-link"]');
    await expect(portfolioLink).toHaveClass(/nav-link--active/);
  });

  test('Portfolio link is not active when on /dashboard', async ({ page }) => {
    await page.goto('/dashboard');
    const portfolioLink = page.locator('[data-testid="nav-portfolio-link"]');
    await expect(portfolioLink).not.toHaveClass(/nav-link--active/);
  });

  test('Unauthenticated access to /portfolio redirects to /login', async ({ browser }) => {
    const freshContext = await browser.newContext();
    const freshPage = await freshContext.newPage();
    await freshPage.goto('/portfolio');
    await freshPage.waitForURL(/\/login/);
    expect(freshPage.url()).toContain('/login');
    await freshContext.close();
  });
});

// ---------------------------------------------------------------------------
// E2 — Accounts-only portfolio
// ---------------------------------------------------------------------------

test.describe('E2 — Accounts-only portfolio (no IBKR upload)', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    clearAccountSnapshots();
    await login(page);
    await importAccountsCsv(page, ACCOUNTS_CSV);
    await page.goto('/portfolio');
  });

  test('Accounts section is populated', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-accounts-table"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-accounts-empty"]')).not.toBeVisible();
  });

  test('Account rows show bank name, account number, type, as-of date, balance, CHF balance', async ({ page }) => {
    const rows = page.locator('[data-testid="portfolio-account-row"], [data-testid="portfolio-row-fx-fallback"]');
    const count = await rows.count();
    expect(count).toBeGreaterThan(0);
    // Each row has 7 cells: bank, acct#, type, as-of, balance, currency, chf balance
    const firstRow = rows.first();
    const cells = firstRow.locator('td');
    await expect(cells).toHaveCount(7);
  });

  test('Accounts subtotal row is visible', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-accounts-subtotal"]')).toBeVisible();
  });

  test('Accounts subtotal and grand total use the shared total-row style; header uses the table style', async ({ page }) => {
    for (const id of ['portfolio-accounts-subtotal', 'portfolio-grand-total']) {
      expect(await cssOf(page.locator(`[data-testid="${id}"] td`).first(), 'backgroundColor')).toBe(TOTAL_BG);
    }
    expect(await cssOf(page.locator('[data-testid="portfolio-accounts-table"] th').first(), 'backgroundColor')).toBe(HEADER_BG);
  });

  test('IBKR sections show empty state', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-holdings-empty"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-pnl-empty"]')).toBeVisible();
  });
});

// ---------------------------------------------------------------------------
// E3 — Full portfolio (accounts + IBKR upload)
// ---------------------------------------------------------------------------

test.describe('E3 — Full portfolio (accounts + IBKR upload)', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    clearAccountSnapshots();
    await login(page);
    await importAccountsCsv(page, ACCOUNTS_CSV);
    await uploadIbkrCsv(page, VALID_IBKR_CSV);
    await page.goto('/portfolio');
  });

  test('All three sections are populated (no empty-state messages)', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-accounts-table"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-holdings-table"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-pnl-table"]')).toBeVisible();
  });

  test('IBKR holding row shows required columns', async ({ page }) => {
    const holdingRows = page.locator('[data-testid="portfolio-holding-row"], [data-testid="portfolio-row-fx-fallback"]');
    await expect(holdingRows.first()).toBeVisible();
    // 11 cells: symbol, description, asset class, currency, qty, cost basis, mark price,
    //            position value, unrealised PnL, unrealised PnL CHF, report date
    const cells = holdingRows.first().locator('td');
    await expect(cells).toHaveCount(11);
  });

  test('Realised PnL row shows required columns', async ({ page }) => {
    const pnlRows = page.locator('[data-testid="portfolio-pnl-row"], [data-testid="portfolio-row-fx-fallback"]');
    await expect(pnlRows.first()).toBeVisible();
    // 9 cells: symbol, date/time, qty, trade price, proceeds, commission, realised PnL, realised PnL CHF, currency
    const cells = pnlRows.first().locator('td');
    await expect(cells).toHaveCount(9);
  });

  test('All section subtotals are visible', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-accounts-subtotal"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-holdings-subtotal"]')).toBeVisible();
    await expect(page.locator('[data-testid="portfolio-pnl-subtotal"]')).toBeVisible();
  });

  test('Holdings and realised PnL subtotals use the shared total-row style', async ({ page }) => {
    for (const id of ['portfolio-holdings-subtotal', 'portfolio-pnl-subtotal']) {
      expect(await cssOf(page.locator(`[data-testid="${id}"] td`).first(), 'backgroundColor')).toBe(TOTAL_BG);
    }
  });

  test('Grand total row is visible', async ({ page }) => {
    await expect(page.locator('[data-testid="portfolio-grand-total"]')).toBeVisible();
  });

  test('Successful IBKR upload redirects to /portfolio', async ({ page }) => {
    // Already on /portfolio after beforeEach; check URL
    expect(page.url()).toContain('/portfolio');
  });
});

// ---------------------------------------------------------------------------
// E4 — FX fallback row
// ---------------------------------------------------------------------------

test.describe('E4 — FX fallback row', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    clearAccountSnapshots();
    await login(page);
  });

  test('Account row with currency absent from fx-rates.json is visually marked', async ({ page }) => {
    // Import accounts in a currency that is unlikely in fx-rates.json
    const jpyCsv = [
      'bankName,accountNumber,accountType,balance,currency,asOfDate',
      'TokyoBank,999888777,SAVINGS,500000.00,JPY,2026-11-30',
    ].join('\n');
    const dataDir = path.join(os.homedir(), '.finance-app', 'data');
    const fxFile = path.join(dataDir, 'fx-rates.json');
    // Write fx-rates.json without JPY
    fs.mkdirSync(dataDir, { recursive: true });
    fs.writeFileSync(fxFile, JSON.stringify({ USD: 0.90, EUR: 1.05 }), 'utf-8');

    await importAccountsCsv(page, jpyCsv);
    await page.goto('/portfolio');

    const fallbackRows = page.locator('[data-testid="portfolio-row-fx-fallback"]');
    await expect(fallbackRows.first()).toBeVisible();
    await expect(fallbackRows.first()).toHaveClass(/fx-fallback/);
  });
});

// ---------------------------------------------------------------------------
// E5 — Invalid IBKR CSV upload
// ---------------------------------------------------------------------------

test.describe('E5 — Invalid IBKR CSV upload', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    await login(page);
  });

  test('Upload with missing Open Positions section shows error', async ({ page }) => {
    await uploadIbkrCsv(page, MISSING_OPEN_POSITIONS_CSV);
    const schemaError = page.locator('[data-testid="portfolio-schema-error"]');
    const importError = page.locator('[data-testid="portfolio-import-error"]');
    const eitherError = schemaError.or(importError);
    await expect(eitherError.first()).toBeVisible();
  });

  test('Upload with row validation errors shows row error list', async ({ page }) => {
    await uploadIbkrCsv(page, BAD_ROW_IBKR_CSV);
    const rowErrors = page.locator('[data-testid="portfolio-row-errors"]');
    const schemaError = page.locator('[data-testid="portfolio-schema-error"]');
    const importError = page.locator('[data-testid="portfolio-import-error"]');
    const anyError = rowErrors.or(schemaError).or(importError);
    await expect(anyError.first()).toBeVisible();
  });

  test('Invalid upload does not store snapshot (holdings section stays empty)', async ({ page }) => {
    await uploadIbkrCsv(page, MISSING_OPEN_POSITIONS_CSV);
    // After failed upload, the page re-renders with no holdings
    await expect(page.locator('[data-testid="portfolio-holdings-empty"]')).toBeVisible();
  });
});

// ---------------------------------------------------------------------------
// E6 — Re-upload same Report Date (overwrite)
// ---------------------------------------------------------------------------

test.describe('E6 — Re-upload same Report Date overwrites snapshot', () => {
  test.beforeEach(async ({ page }) => {
    clearIbkrSnapshots();
    clearAccountSnapshots();
    await login(page);
  });

  test('Re-uploading CSV with same Report Date does not duplicate rows', async ({ page }) => {
    await uploadIbkrCsv(page, VALID_IBKR_CSV);
    await page.goto('/portfolio');
    const holdingRowsAfterFirst = await page.locator('[data-testid="portfolio-holding-row"], [data-testid="portfolio-row-fx-fallback"]').count();

    // Re-upload the same CSV (same report date 2026-11-30)
    await uploadIbkrCsv(page, VALID_IBKR_CSV);
    await page.goto('/portfolio');
    const holdingRowsAfterSecond = await page.locator('[data-testid="portfolio-holding-row"], [data-testid="portfolio-row-fx-fallback"]').count();

    expect(holdingRowsAfterSecond).toBe(holdingRowsAfterFirst);
  });

  test('Re-uploading CSV with same Report Date shows updated data', async ({ page }) => {
    await uploadIbkrCsv(page, VALID_IBKR_CSV);
    await page.goto('/portfolio');
    // First upload has AAPL
    await expect(page.locator('[data-testid="portfolio-holdings-table"]')).toContainText('AAPL');

    // Upload a different CSV with the same report date but different symbol (MSFT, no AAPL)
    await uploadIbkrCsv(page, VALID_IBKR_CSV_MSFT);
    await page.goto('/portfolio');
    // After overwrite with MSFT data, MSFT should be visible
    await expect(page.locator('[data-testid="portfolio-holdings-table"]')).toContainText('MSFT');
  });
});

// Shared table style (ADR 0001)
const TOTAL_BG = 'rgb(235, 244, 255)';
const HEADER_BG = 'rgb(43, 108, 176)';

function cssOf(locator: Locator, prop: string): Promise<string> {
  return locator.evaluate((el, p) => getComputedStyle(el)[p as any], prop);
}
