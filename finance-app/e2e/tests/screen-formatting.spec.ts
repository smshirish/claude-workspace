import { test, expect, Locator, Page } from '@playwright/test';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';
import { login } from './helpers/auth';
import { importAccounts } from './helpers/importAccounts';

const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const AS_OF = '2026-12-05';
const BANK = 'FmtBank';

const ACCOUNTS_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  `${BANK},FMT-1,SAVINGS,12345.67,USD,${AS_OF}`,
  `${BANK},FMT-2,CHECKING,-1234.5,USD,${AS_OF}`,
].join('\n');

const IBKR_CSV = [
  '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
  '"Open Positions","Data","FMTPOS","Fmt Stock","STK","USD","1500","14000","1500.5","15000.25","-1234.5","2026-12-05"',
  '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
  '"Trades","Data","FMTTRD","2026-12-05 14:30:00","-0.125","1550","7750","-1","1074.5","USD"',
].join('\n');

const AMOUNT = /^-?\d{1,3}('\d{3})*\.\d{2}$/;

/** Stored files as they were before the spec, so the imports leave no trace. */
const saved = new Map<string, Buffer>();
const dataFiles = () => fs.readdirSync(DATA_DIR, { withFileTypes: true })
  .filter((e) => e.isFile()).map((e) => e.name);

/** Cells of one row, keyed by header text (sort arrows stripped). */
async function rowByHeader(table: Locator, rowText: string): Promise<Record<string, string>> {
  const headers = (await table.locator('thead th').allInnerTexts()).map((h) => h.replace(/[↑↓]/g, '').trim());
  const row = table.locator('tbody tr').filter({ hasText: rowText });
  await expect(row).toHaveCount(1);
  const cells = await row.locator('td').allInnerTexts();
  return Object.fromEntries(headers.map((h, i) => [h.toLowerCase(), cells[i].trim()]));
}

/** Computed alignment of header and body cells must be right for number columns, left otherwise. */
async function expectAlignment(table: Locator, numberColumns: string[]): Promise<void> {
  const headers = table.locator('thead th');
  const names = (await headers.allTextContents()).map((h) => h.replace(/[↑↓]/g, '').trim());
  for (const n of numberColumns) expect(names).toContain(n);
  for (const [i, name] of names.entries()) {
    const expected = numberColumns.includes(name) ? /^right$/ : /^(left|start)$/;
    await expect(headers.nth(i), `header ${name}`).toHaveCSS('text-align', expected);
    await expect(table.locator('tbody tr').first().locator('td').nth(i), `cell ${name}`)
      .toHaveCSS('text-align', expected);
  }
}

const accountsUrl = `/accounts?asOfDate=${AS_OF}&bankName=${BANK}`;

const SHOTS = path.join(__dirname, '..', '..', 'tools', 'screenshots', 'output', 'O_screen_formatting');
const shot = (page: Page, name: string) => page.screenshot({ path: path.join(SHOTS, name), fullPage: true });

test.describe('#31 — screen formatting rules', () => {
  test.beforeAll(async ({ browser, baseURL }) => {
    fs.mkdirSync(DATA_DIR, { recursive: true });
    for (const f of dataFiles()) saved.set(f, fs.readFileSync(path.join(DATA_DIR, f)));
    fs.writeFileSync(path.join(DATA_DIR, 'fx-rates.json'), JSON.stringify({ USD: 0.8812, EUR: 1.05 }));

    const page = await browser.newPage({ baseURL });
    await login(page);
    const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'fmt-e2e-'));
    const accounts = path.join(dir, 'accounts.csv');
    fs.writeFileSync(accounts, ACCOUNTS_CSV);
    await importAccounts(page, accounts);
    fs.rmSync(dir, { recursive: true });

    await page.goto('/import');
    await page.setInputFiles('[data-testid="import-file-input"]', {
      name: 'ibkr-activity.csv', mimeType: 'text/csv', buffer: Buffer.from(IBKR_CSV),
    });
    await page.click('[data-testid="import-upload-button"]');
    await page.click('[data-testid="import-confirm-button"]');
    await page.waitForURL(/\/portfolio/);
    await page.close();
  });

  test.afterAll(() => {
    for (const f of dataFiles()) if (!saved.has(f)) fs.rmSync(path.join(DATA_DIR, f));
    for (const [f, content] of saved) fs.writeFileSync(path.join(DATA_DIR, f), content);
  });

  test.beforeEach(async ({ page }) => login(page));

  test('every page has exactly one h1.page-title', async ({ page }) => {
    for (const url of ['/dashboard', '/accounts', '/portfolio', '/import']) {
      await page.goto(url);
      await expect(page.locator('h1'), url).toHaveCount(1);
      await expect(page.locator('h1'), url).toHaveClass('page-title');
      if (url === '/dashboard') await shot(page, '03_dashboard_title.png');
      if (url === '/import') await shot(page, '04_import_title.png');
    }
  });

  test('Accounts table formats amounts, dates, currency and total', async ({ page }) => {
    await page.goto(accountsUrl);
    const table = page.getByTestId('accounts-table');
    const first = await rowByHeader(table, 'FMT-1');
    expect(first['balance']).toBe("12'345.67");
    expect(first['currency']).toBe('USD');
    expect(first['as of date']).toBe('05.12.2026');
    expect((await rowByHeader(table, 'FMT-2'))['balance']).toBe("-1'234.50");
    await expect(page.getByTestId('accounts-total-balance')).toHaveText("11'111.17");
    await shot(page, '01_accounts_formatting.png');
  });

  test('Portfolio account rows and subtotal are formatted', async ({ page }) => {
    await page.goto('/portfolio');
    const row = await rowByHeader(page.getByTestId('portfolio-accounts-table'), 'FMT-2');
    expect(row['balance']).toBe("-1'234.50");
    expect(row['currency']).toBe('USD');
    expect(row['as-of date']).toBe('05.12.2026');
    expect(row['balance (chf)']).toMatch(AMOUNT);
    await expect(page.getByTestId('portfolio-accounts-subtotal').locator('td').last()).toHaveText(AMOUNT);
  });

  test('Portfolio holdings are formatted: amounts, FX rate, quantity, date', async ({ page }) => {
    await page.goto('/portfolio');
    const row = await rowByHeader(page.getByTestId('portfolio-holdings-table'), 'FMTPOS');
    expect(row).toMatchObject({
      'currency': 'USD', 'fx rate': '0.8812', 'quantity': '1500', 'cost basis': "14'000.00",
      'mark price': "1'500.50", 'position value': "15'000.25", 'unrealised pnl': "-1'234.50",
      'report date': '05.12.2026',
    });
    expect(row['unrealised pnl (chf)']).toMatch(AMOUNT);
    await expect(page.getByTestId('portfolio-holdings-subtotal').locator('td.num')).toHaveText(AMOUNT);
  });

  test('Portfolio realised P&L is formatted, including date-time and totals', async ({ page }) => {
    await page.goto('/portfolio');
    const row = await rowByHeader(page.getByTestId('portfolio-pnl-table'), 'FMTTRD');
    expect(row).toMatchObject({
      'date/time': '05.12.2026 14:30', 'quantity': '-0.125', 'trade price': "1'550.00",
      'proceeds': "7'750.00", 'commission': '-1.00', 'realised pnl': "1'074.50",
      'currency': 'USD', 'fx rate': '0.8812',
    });
    expect(row['realised pnl (chf)']).toMatch(AMOUNT);
    await expect(page.getByTestId('portfolio-pnl-subtotal').locator('td.num')).toHaveText(AMOUNT);
    await expect(page.getByTestId('portfolio-grand-total').locator('td').last()).toHaveText(AMOUNT);
    await shot(page, '02_portfolio_formatting.png');
  });

  test('number columns are right-aligned, text and date columns left-aligned', async ({ page }) => {
    await page.goto(accountsUrl);
    await expectAlignment(page.getByTestId('accounts-table'), ['Balance']);
    await expect(page.getByTestId('accounts-total-balance')).toHaveCSS('text-align', 'right');

    await page.goto('/portfolio');
    await expectAlignment(page.getByTestId('portfolio-accounts-table'), ['Balance', 'Balance (CHF)']);
    await expectAlignment(page.getByTestId('portfolio-holdings-table'), [
      'FX Rate', 'Quantity', 'Cost Basis', 'Mark Price', 'Position Value', 'Position Value (CHF)',
      'Unrealised PnL', 'Unrealised PnL (CHF)',
    ]);
    await expectAlignment(page.getByTestId('portfolio-pnl-table'), [
      'Quantity', 'Trade Price', 'Proceeds', 'Commission', 'Realised PnL', 'Realised PnL (CHF)', 'FX Rate',
    ]);
    for (const id of ['accounts-subtotal', 'holdings-subtotal', 'pnl-subtotal', 'grand-total']) {
      await expect(page.getByTestId(`portfolio-${id}`).locator('td.num'), id)
        .toHaveCSS('text-align', 'right');
    }
  });
});
