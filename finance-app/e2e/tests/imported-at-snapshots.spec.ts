import { test, expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';
import { login } from './helpers/auth';
import { clearAccountSnapshots, submitAccountsFile } from './helpers/importAccounts';

// #34: every confirmed import is its own snapshot, selectable by imported-at.

test.describe.configure({ mode: 'serial' });

const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const q = (id: string) => `[data-testid="${id}"]`;

function daysAgo(days: number): string {
  const d = new Date();
  d.setDate(d.getDate() - days);
  return [d.getFullYear(), d.getMonth() + 1, d.getDate()].map(n => String(n).padStart(2, '0')).join('-');
}

function clearPortfolioFiles(): void {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  fs.readdirSync(DATA_DIR)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f) || f === 'trades.csv')
    .forEach(f => fs.unlinkSync(path.join(DATA_DIR, f)));
}

function accountsCsv(date: string, chase: string, wells: string): string {
  return [
    'bankName,accountNumber,accountType,balance,currency,asOfDate',
    `Chase,000111222,CHECKING,${chase},USD,${date}`,
    `Wells Fargo,333444555,SAVINGS,${wells},USD,${date}`,
  ].join('\n');
}

async function importAccountsCsv(page: Page, csv: string): Promise<void> {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'finance-e2e-'));
  const file = path.join(dir, 'accounts.csv');
  fs.writeFileSync(file, csv, 'utf-8');
  await submitAccountsFile(page, file);
  fs.rmSync(dir, { recursive: true, force: true });
}

function ibkrCsv(date: string, aaplQty: string, vtQty: string): string {
  return [
    '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
    `"Open Positions","Data","AAPL","Apple Inc","STK","USD","${aaplQty}","1400","150","1500","100","${date}"`,
    `"Open Positions","Data","VT","World ETF","ETF","USD","${vtQty}","2500","100","2000","-500","${date}"`,
    '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
    '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
  ].join('\n');
}

async function importPortfolio(page: Page, date: string, aaplQty: string, vtQty: string): Promise<void> {
  await page.goto('/import');
  await page.setInputFiles(q('import-file-input'),
    { name: 'ibkr.csv', mimeType: 'text/csv', buffer: Buffer.from(ibkrCsv(date, aaplQty, vtQty)) });
  await page.click(q('import-upload-button'));
  await page.click(q('import-confirm-button'));
  await page.waitForURL(/\/portfolio/);
}

const FX_FILE = path.join(DATA_DIR, 'fx-rates.json');
let savedFx: string | null = null;

test.beforeAll(() => {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  savedFx = fs.existsSync(FX_FILE) ? fs.readFileSync(FX_FILE, 'utf-8') : null;
  fs.writeFileSync(FX_FILE, JSON.stringify({ USD: 0.90, EUR: 1.05, JPY: 0.006 }), 'utf-8');
});

test.afterAll(() => {
  if (savedFx === null) { if (fs.existsSync(FX_FILE)) fs.unlinkSync(FX_FILE); }
  else fs.writeFileSync(FX_FILE, savedFx, 'utf-8');
  clearAccountSnapshots();
  clearPortfolioFiles();
});

const optionValues = async (page: Page, sel: string) =>
  page.locator(`${sel} option`).evaluateAll(os => os.map(o => (o as HTMLOptionElement).value));

// ---------------------------------------------------------------------------
// Accounts
// ---------------------------------------------------------------------------

test.describe('Accounts imports', () => {
  test.beforeEach(async ({ page }) => {
    clearAccountSnapshots();
    await login(page);
    await importAccountsCsv(page, accountsCsv('2026-08-31', '100.00', '200.00'));
    await page.waitForTimeout(50);
    await importAccountsCsv(page, accountsCsv('2026-08-31', '111.00', '222.00'));
    await page.goto('/accounts');
  });

  test('E2E-1/2: same as-of date twice → two entries newest first; default is newest; older shows first balances', async ({ page }) => {
    const values = await optionValues(page, q('snapshot-date-select'));
    expect(values).toHaveLength(2);
    const labels = await page.locator(`${q('snapshot-date-select')} option`).allTextContents();
    for (const l of labels) expect(l).toMatch(/Imported \d{2}\.\d{2}\.\d{4} \d{2}:\d{2}.*31\.08\.2026/);

    // default = newest (second import)
    await expect(page.locator(q('accounts-table'))).toContainText('111.00');
    await expect(page.locator(q('accounts-imported-at'))).toBeVisible();
    await expect(page.locator(q('accounts-imported-at'))).toContainText('Imported:');

    await page.selectOption(q('snapshot-date-select'), values[1]);
    await page.waitForURL(/importId=/);
    await expect(page.locator(q('accounts-table'))).toContainText('100.00');
    await expect(page.locator(q('accounts-table'))).not.toContainText('111.00');
  });

  test('E2E-3: filter and sort kept when changing import; sort keeps import', async ({ page }) => {
    const values = await optionValues(page, q('snapshot-date-select'));
    await page.click(q('sort-balance'));
    await page.waitForLoadState('networkidle');
    await page.fill(q('filter-bankName-input'), 'Chase');
    await page.click(q('filter-submit-button'));
    await page.waitForLoadState('networkidle');

    await page.selectOption(q('snapshot-date-select'), values[1]);
    await page.waitForURL(/importId=/);
    await expect(page.locator(q('filter-bankName-input'))).toHaveValue('Chase');
    await expect(page.locator(q('accounts-table'))).toContainText('100.00');
    await expect(page.locator(q('accounts-table'))).not.toContainText('Wells Fargo');
    expect(page.url()).toContain('sortField=balance');

    await page.click(q('sort-balance'));
    await page.waitForLoadState('networkidle');
    expect(page.url()).toContain('importId=' + encodeURIComponent(values[1]));
    await expect(page.locator(q('accounts-table'))).toContainText('100.00');
  });

  test('E2E-8a: bogus importId → 200, default import', async ({ page }) => {
    const resp = await page.goto('/accounts?importId=bogus');
    expect(resp!.status()).toBe(200);
    await expect(page.locator(q('accounts-table'))).toContainText('111.00');
  });
});

// ---------------------------------------------------------------------------
// Portfolio
// ---------------------------------------------------------------------------

test.describe('Portfolio imports', () => {
  const recent = daysAgo(1);

  test.beforeEach(async ({ page }) => {
    clearPortfolioFiles();
    await login(page);
    await importPortfolio(page, recent, '10', '20');
    await page.waitForTimeout(50);
    await importPortfolio(page, recent, '30', '40');
    await page.goto('/portfolio');
  });

  test('E2E-4/5: same report date twice → both listed newest first; default = latest; older shows its holdings', async ({ page }) => {
    const values = await optionValues(page, q('portfolio-import-select'));
    expect(values).toHaveLength(2);
    const labels = await page.locator(`${q('portfolio-import-select')} option`).allTextContents();
    for (const l of labels) expect(l).toMatch(/Imported \d{2}\.\d{2}\.\d{4} \d{2}:\d{2}.*report \d{2}\.\d{2}\.\d{4}/);

    await expect(page.locator(q('portfolio-imported-at'))).toBeVisible();
    const qty = page.locator(`${q('portfolio-holdings-table')} tbody tr`).first();
    await expect(qty).toContainText('30');

    await page.selectOption(q('portfolio-import-select'), values[1]);
    await page.waitForURL(/importId=/);
    await expect(page.locator(`${q('portfolio-holdings-table')} tbody tr`).first()).toContainText('10');
    await expect(page.locator(q('portfolio-imported-at'))).toBeVisible();
  });

  test('E2E-6: symbol filter + sort kept when switching import; sort keeps import', async ({ page }) => {
    const values = await optionValues(page, q('portfolio-import-select'));
    await page.fill(q('portfolio-filter-symbol-input'), 'AAPL');
    await page.click(q('portfolio-filter-submit-button'));
    await page.click(q('sort-symbol'));
    await page.waitForLoadState('networkidle');

    await page.selectOption(q('portfolio-import-select'), values[1]);
    await page.waitForURL(/importId=/);
    await expect(page.locator(q('portfolio-filter-symbol-input'))).toHaveValue('AAPL');
    expect(page.url()).toContain('sortField=symbol');
    await expect(page.locator(`${q('portfolio-holdings-table')} tbody tr`)).toHaveCount(1);

    await page.click(q('sort-symbol'));
    await page.waitForLoadState('networkidle');
    expect(page.url()).toContain('importId=' + encodeURIComponent(values[1]));
  });

  test('E2E-8b: bogus importId → 200, default import', async ({ page }) => {
    const resp = await page.goto('/portfolio?importId=bogus');
    expect(resp!.status()).toBe(200);
    await expect(page.locator(`${q('portfolio-holdings-table')} tbody tr`).first()).toContainText('30');
  });
});

test.describe('Portfolio stale handling', () => {
  test('E2E-7: older import with old report date → no stale warning; accounts and P&L unchanged', async ({ page }) => {
    clearPortfolioFiles();
    await login(page);
    await importPortfolio(page, daysAgo(30), '10', '20');   // old report date
    await page.waitForTimeout(50);
    await importPortfolio(page, daysAgo(1), '30', '40');    // latest report date (default)
    await page.goto('/portfolio');
    await expect(page.locator(q('portfolio-stale-warning'))).toHaveCount(0); // default is recent

    const pnlDefault = await page.locator(q('portfolio-pnl-section')).innerText();
    const accountsDefault = await page.locator(q('portfolio-accounts-section')).innerText();

    const values = await optionValues(page, q('portfolio-import-select'));
    // older-report import: value whose label has the old date
    const labels = await page.locator(`${q('portfolio-import-select')} option`).allTextContents();
    const oldIdx = labels.findIndex(l => l.includes(daysAgo(30).split('-').reverse().join('.')));
    expect(oldIdx).toBeGreaterThanOrEqual(0);
    await page.selectOption(q('portfolio-import-select'), values[oldIdx]);
    await page.waitForURL(/importId=/);

    await expect(page.locator(q('portfolio-stale-warning'))).toHaveCount(0);
    expect(await page.locator(q('portfolio-pnl-section')).innerText()).toBe(pnlDefault);
    expect(await page.locator(q('portfolio-accounts-section')).innerText()).toBe(accountsDefault);
  });
});
