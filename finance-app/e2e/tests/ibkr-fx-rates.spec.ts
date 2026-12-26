import { test, expect, Page, Locator } from '@playwright/test';
import { login } from './helpers/auth';
import { importAccounts } from './helpers/importAccounts';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';

const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const SAMPLES = path.join(__dirname, '..', 'sample_data');
const SAMPLE = path.join(SAMPLES, 'OpenPositionsFlexMyFInAppv1_sanitised.csv');
const RATES_FILE = path.join(DATA_DIR, 'ibkr-fx-rates.csv');
// Files this spec resets; the whole data dir is restored afterwards.
const RESET = /^(ibkr-positions-.*|ibkr-trades-.*|trades|ibkr-fx-rates|accounts.*)\.csv$/;

const POST_HEADER = 'HEADER,POST,Symbol,Description,AssetClass,CurrencyPrimary,Quantity,CostBasisMoney,MarkPrice,PositionValue,FifoPnlUnrealized,ReportDate';
const RATE_HEADER = 'HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate';
const position = (symbol: string, ccy: string) =>
  `DATA,POST,${symbol},${symbol} Stock,STK,${ccy},1,90,100,100,10,05/12/2026`;

const csv = (name: string, lines: string[]) =>
  ({ name, mimeType: 'text/csv', buffer: Buffer.from(lines.join('\n')) });

async function upload(page: Page, file: string | ReturnType<typeof csv>, type?: string) {
  await page.goto('/import');
  if (type) await page.selectOption('[data-testid="import-datatype-select"]', type);
  await page.setInputFiles('[data-testid="import-file-input"]', file);
  await page.click('[data-testid="import-upload-button"]');
  await page.waitForLoadState('networkidle');
}

async function importFile(page: Page, file: string | ReturnType<typeof csv>, type?: string) {
  await upload(page, file, type);
  await expect(page.getByTestId('import-confirm-button')).toBeEnabled();
  await page.getByTestId('import-confirm-button').click();
  await page.waitForURL(/\/portfolio/);
}

/** Row of `table` having a cell with exactly `key`. */
const row = (page: Page, table: string, key: string) =>
  page.getByTestId(table).locator('tbody tr')
    .filter({ has: page.getByRole('cell', { name: key, exact: true }) });

async function cell(page: Page, table: string, key: string, header: string): Promise<Locator> {
  const headers = (await page.getByTestId(table).locator('thead th').allTextContents()).map(h => h.trim());
  expect(headers, `column ${header}`).toContain(header);
  return row(page, table, key).locator('td').nth(headers.indexOf(header));
}

async function expectRate(page: Page, table: string, key: string, rate: string, date: string | null) {
  const fx = await cell(page, table, key, 'FX Rate');
  await expect(fx).toContainText(rate);
  const dateTag = fx.getByTestId('portfolio-fx-rate-date');
  if (date) await expect(dateTag).toHaveText(date);
  else await expect(dateTag).toHaveCount(0);
}

const totals = (page: Page) => Promise.all(
  ['portfolio-holdings-subtotal', 'portfolio-grand-total'].map(id => page.getByTestId(id).innerText()));

test.describe('#32 — IBKR FX rates', () => {
  test.describe.configure({ mode: 'serial' });

  const backup = new Map<string, Buffer>();
  const mapping = path.resolve(__dirname, '..', '..', process.env.MAPPING_FILE ?? 'local/mapping.json');
  let originalMapping: Buffer | null = null;

  test.beforeAll(() => {
    fs.mkdirSync(DATA_DIR, { recursive: true });
    for (const f of fs.readdirSync(DATA_DIR)) {
      const file = path.join(DATA_DIR, f);
      if (!fs.statSync(file).isFile()) continue;
      backup.set(f, fs.readFileSync(file));
      if (RESET.test(f)) fs.unlinkSync(file);
    }
    originalMapping = fs.existsSync(mapping) ? fs.readFileSync(mapping) : null;
    fs.writeFileSync(path.join(DATA_DIR, 'FxRates.yaml'), 'pairs:\n  - USD/CHF\n  - EUR/CHF\n');
    // USD/EUR differ from the IBKR rates; GBP is json-only; SEK is in neither.
    fs.writeFileSync(path.join(DATA_DIR, 'fx-rates.json'), JSON.stringify({ USD: 0.5, EUR: 0.6, GBP: 1.1 }));
  });

  test.afterAll(() => {
    for (const f of fs.readdirSync(DATA_DIR)) {
      const file = path.join(DATA_DIR, f);
      if (fs.statSync(file).isFile() && !backup.has(f)) fs.unlinkSync(file);
    }
    backup.forEach((content, f) => fs.writeFileSync(path.join(DATA_DIR, f), content));
    if (originalMapping) fs.writeFileSync(mapping, originalMapping);
    else fs.rmSync(mapping, { force: true });
  });

  test.beforeEach(async ({ page }) => { await login(page); });

  test('sample file imports without errors and shows the IBKR rate with its date', async ({ page }) => {
    await importFile(page, SAMPLE);
    await expectRate(page, 'portfolio-holdings-table', 'BBW', '0.8526', '04.12.2026');
    // 400 x 0.85257
    await expect(await cell(page, 'portfolio-holdings-table', 'BBW', 'Unrealised PnL (CHF)')).toHaveText('341.03');
  });

  test('zero rate is rejected and nothing changes', async ({ page }) => {
    await page.goto('/portfolio');
    const before = await totals(page);
    const stored = fs.readFileSync(RATES_FILE, 'utf8');

    await upload(page, path.join(SAMPLES, 'ibkr_fx_zero_rate.csv'));
    await expect(page.getByText('Rate must be > 0')).toBeVisible();
    await expect(page.locator('[data-testid="import-confirm-button"]:enabled')).toHaveCount(0);

    await page.goto('/portfolio');
    expect(await totals(page)).toEqual(before);
    await expect(row(page, 'portfolio-holdings-table', 'ZZREJECT')).toHaveCount(0);
    expect(fs.readFileSync(RATES_FILE, 'utf8')).toBe(stored);
  });

  const invalid: [string, string, string, string][] = [
    ['unparseable date', RATE_HEADER, 'DATA,RATE,2026/12/05,USD,CHF,0.9', 'Date/Time'],
    ['unparseable rate', RATE_HEADER, 'DATA,RATE,05/12/2026,USD,CHF,abc', 'Rate'],
    ['negative rate', RATE_HEADER, 'DATA,RATE,05/12/2026,USD,CHF,-0.5', 'Rate must be > 0'],
    ['missing header column', 'HEADER,RATE,Date/Time,FromCurrency,ToCurrency', 'DATA,RATE,05/12/2026,USD,CHF', 'Missing column'],
  ];
  for (const [name, header, data, message] of invalid) {
    test(`${name} is rejected on the Import page`, async ({ page }) => {
      const stored = fs.readFileSync(RATES_FILE, 'utf8');
      await upload(page, csv('bad.csv', [POST_HEADER, position('ZZREJECT', 'USD'), header, data]));
      await expect(page.locator('main')).toContainText(message);
      await expect(page.locator('[data-testid="import-confirm-button"]:enabled')).toHaveCount(0);
      expect(fs.readFileSync(RATES_FILE, 'utf8')).toBe(stored);
      await page.goto('/portfolio');
      await expect(row(page, 'portfolio-holdings-table', 'ZZREJECT')).toHaveCount(0);
    });
  }

  test('file without RATE section keeps the stored rate', async ({ page }) => {
    await importFile(page, path.join(SAMPLES, 'ibkr_fx_no_rate_section.csv'));
    await expectRate(page, 'portfolio-holdings-table', 'FXUSD', '0.8526', '04.12.2026');
  });

  test('older-dated rate does not replace the stored one', async ({ page }) => {
    await importFile(page, path.join(SAMPLES, 'ibkr_fx_older_rate.csv'));
    await expectRate(page, 'portfolio-holdings-table', 'FXUSD', '0.8526', '04.12.2026');
  });

  test('conversion order applies to all tables and totals', async ({ page }) => {
    // Not testInfo.outputPath(): its folder name has a "—", which Chromium can't upload from without a UTF-8 locale.
    const accounts = csv('accounts.csv', [
      'bankName,accountNumber,accountType,balance,currency,asOfDate',
      ...['USD', 'GBP', 'SEK'].map((c, i) => `FxBank,FX-${i},SAVINGS,100.00,${c},2026-12-05`),
    ]);
    await importAccounts(page, accounts);
    await importFile(page, csv('trades.csv', [
      'Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID',
      ...['USD', 'GBP', 'SEK'].map((c, i) => `TR${c},01/12/2026 10:00,-1,100,100,-1,20,${c},9000${i}`),
    ]), 'TRADES');
    // Unlisted (invalid) and reversed pairs are ignored.
    await importFile(page, csv('mixed.csv', [
      POST_HEADER, ...['USD', 'EUR', 'GBP', 'SEK'].map(c => position(`FX${c}`, c)),
      RATE_HEADER,
      'DATA,RATE,bad-date,GBP,CHF,-1',
      'DATA,RATE,05/12/2026,CHF,USD,1.2345',
    ]));

    const expected = [
      // currency, rate, date, account CHF, holding PnL CHF, trade PnL CHF
      ['USD', '0.8526', '04.12.2026', '85.26', '8.53', '17.05'],
      ['GBP', '1.1000', null, '110.00', '11.00', '22.00'],
      ['SEK', '1.0000', null, '100.00', '10.00', '20.00'],
    ] as const;
    for (const [ccy, rate, date, balanceChf, holdingChf, tradeChf] of expected) {
      await expect(await cell(page, 'portfolio-accounts-table', ccy, 'Balance (CHF)')).toHaveText(balanceChf);
      await expectRate(page, 'portfolio-holdings-table', `FX${ccy}`, rate, date);
      await expect(await cell(page, 'portfolio-holdings-table', `FX${ccy}`, 'Unrealised PnL (CHF)')).toHaveText(holdingChf);
      await expectRate(page, 'portfolio-pnl-table', `TR${ccy}`, rate, date);
      await expect(await cell(page, 'portfolio-pnl-table', `TR${ccy}`, 'Realised PnL (CHF)')).toHaveText(tradeChf);
      for (const [table, key] of [['accounts', ccy], ['holdings', `FX${ccy}`], ['pnl', `TR${ccy}`]]) {
        const r = row(page, `portfolio-${table}-table`, key);
        if (ccy === 'SEK') await expect(r).toHaveAttribute('data-testid', 'portfolio-row-fx-fallback');
        else await expect(r).not.toHaveAttribute('data-testid', 'portfolio-row-fx-fallback');
      }
    }
    await expectRate(page, 'portfolio-holdings-table', 'FXEUR', '0.9231', '04.12.2026');
    await expect(page.getByTestId('portfolio-accounts-subtotal')).toContainText('295.26');
    await expect(page.getByTestId('portfolio-holdings-subtotal')).toContainText('387.57');
    await expect(page.getByTestId('portfolio-pnl-subtotal')).toContainText('59.05');
    await expect(page.getByTestId('portfolio-grand-total')).toContainText('741.88');
  });

  test('latest USD row wins regardless of order; EUR is kept', async ({ page }) => {
    await importFile(page, csv('usd-only.csv', [
      POST_HEADER, position('FXUSD', 'USD'), position('FXEUR', 'EUR'),
      RATE_HEADER,
      'DATA,RATE,06/12/2026,USD,CHF,0.8100',
      'DATA,RATE,07/12/2026,USD,CHF,0.8200',
      'DATA,RATE,05/12/2026,USD,CHF,0.8000',
    ]));
    await expectRate(page, 'portfolio-holdings-table', 'FXUSD', '0.8200', '07.12.2026');
    await expectRate(page, 'portfolio-holdings-table', 'FXEUR', '0.9231', '04.12.2026');
  });
});
