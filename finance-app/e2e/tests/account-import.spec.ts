import { test, expect } from '@playwright/test';
import { login } from './helpers/auth';
import { importAccounts, uploadAccounts } from './helpers/importAccounts';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';

const ROOT = path.join(__dirname, '..');
const D = (f: string) => path.join(ROOT, 'data', f);
const SAMPLE = path.join(ROOT, 'sample_data', 'sanitised_sample_accounts_raw.csv');
// MAPPING_FILE (app.env, exported by bin/env.sh) is relative to finance-app/, as the app resolves it.
const MAPPING = path.resolve(ROOT, '..', process.env.MAPPING_FILE || 'local/anonym_to_real_id.json');
// The tests delete and recreate the app's real mapping file: keep it here and restore it afterwards.
// A backup left by an aborted run is the real file: restore it before taking a new one.
const MAPPING_BACKUP = MAPPING + '.e2e-backup';
const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const q = (id: string) => '[data-testid="' + id + '"]';
const TEST_DATES = ['2026-10-10', '2026-09-30'];

// Every import gets its own file: accounts_<asOfDate>_<imported-at stamp>.csv (#34).
const snapshotFiles = (d: string): string[] => !fs.existsSync(DATA_DIR) ? [] : fs.readdirSync(DATA_DIR)
  .filter(f => f.startsWith('accounts_' + d) && f.endsWith('.csv')).map(f => path.join(DATA_DIR, f));
const removeSnapshots = () => TEST_DATES.flatMap(snapshotFiles).forEach(f => fs.rmSync(f, { force: true }));
const readMapping = (): Record<string, string> => JSON.parse(fs.readFileSync(MAPPING, 'utf-8'));

const restoreMapping = () => {
  if (!fs.existsSync(MAPPING_BACKUP)) return;
  fs.copyFileSync(MAPPING_BACKUP, MAPPING);
  fs.rmSync(MAPPING_BACKUP);
};

test.describe.configure({ mode: 'serial' });

test.describe('Account import (#22)', () => {
  test.beforeAll(() => {
    restoreMapping();
    if (fs.existsSync(MAPPING)) fs.copyFileSync(MAPPING, MAPPING_BACKUP);
  });

  test.afterAll(() => {
    if (fs.existsSync(MAPPING_BACKUP)) restoreMapping();
    else fs.rmSync(MAPPING, { force: true });
  });

  test.beforeEach(async ({ page }) => {
    fs.rmSync(MAPPING, { force: true });
    removeSnapshots();
    await login(page);
  });

  // Later specs read the latest snapshot: do not leave newer-dated ones behind.
  test.afterAll(removeSnapshots);

  test('1-2 raw sample preview then confirm anonymises', async ({ page }) => {
    await uploadAccounts(page, SAMPLE);
    await expect(page.locator(q('import-format-name'))).toContainText('Bank accounts sheet');
    await expect(page.locator(q('import-asof-date'))).toContainText('2026-10-10');
    await expect(page.locator(q('import-row-count'))).toContainText('19');
    await expect(page.locator(q('import-error-list'))).toHaveCount(0);
    await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
    await expect(page.locator(q('import-preview-table'))).toContainText('1037 201 1');
    expect(fs.existsSync(MAPPING)).toBe(false);

    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/accounts/);
    await expect(page.locator(q('import-success-banner'))).toBeVisible();
    await expect(page.locator('[data-testid^="account-row-"]')).toHaveCount(19);
    await expect(page.locator(q('accounts-table'))).toContainText('1037 201 1');

    const map = readMapping();
    const keys = Object.keys(map);
    expect(keys).toHaveLength(19);
    keys.forEach(k => expect(k).toMatch(/^ANON-\d{4}$/));
    const files = snapshotFiles('2026-10-10');
    expect(files).toHaveLength(1);
    const snap = fs.readFileSync(files[0], 'utf-8');
    expect(snap).not.toContain('1037 201 1');
    expect(snap).toMatch(/ANON-\d{4}/);
  });

  test('3 re-import keeps 19 rows and mapping unchanged', async ({ page }) => {
    await importAccounts(page, SAMPLE);
    const before = fs.readFileSync(MAPPING, 'utf-8');
    await importAccounts(page, SAMPLE);
    await expect(page.locator('[data-testid^="account-row-"]')).toHaveCount(19);
    expect(fs.readFileSync(MAPPING, 'utf-8')).toBe(before);
  });

  test('4 existing ids kept, new number gets next id', async ({ page }) => {
    await importAccounts(page, D('accounts_raw_small.csv'));
    const first = readMapping();
    expect(Object.keys(first).sort()).toEqual(['ANON-0001', 'ANON-0002', 'ANON-0003']);
    await importAccounts(page, D('accounts_raw_small_plus_one.csv'));
    const second = readMapping();
    expect(Object.keys(second)).toContain('ANON-0004');
    expect(Object.keys(second)).toHaveLength(4);
    for (const k of Object.keys(first)) expect(second[k]).toBe(first[k]);
  });

  test('5 Finance App CSV stored as given, no mapping file', async ({ page }) => {
    await uploadAccounts(page, D('accounts_financeapp_valid.csv'));
    await expect(page.locator(q('import-format-name'))).toContainText('Finance App accounts CSV');
    await expect(page.locator(q('import-asof-date'))).toContainText('2026-09-30');
    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/accounts/);
    await expect(page.locator(q('accounts-table'))).toContainText('000111222');
    expect(fs.existsSync(MAPPING)).toBe(false);
  });

  const invalid = [
    'accounts_raw_invalid_bad_number.csv',
    'accounts_raw_invalid_bad_date.csv',
    'accounts_raw_invalid_two_dates.csv',
    'accounts_raw_invalid_account_type.csv',
    'accounts_raw_future_date.csv',
  ];
  for (const f of invalid) {
    test('6 invalid fixture ' + f, async ({ page }) => {
      await uploadAccounts(page, D(f));
      await expect(page.locator(q('import-error-list'))).toBeVisible();
      await expect(page.locator('[data-testid^="import-error-"]:not([data-testid="import-error-list"])').first()).toBeVisible();
      await expect(page.locator('.import-row--error').first()).toBeVisible();
      await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
    });
  }

  test('6 summary-only file reports no accounts', async ({ page }) => {
    await uploadAccounts(page, D('accounts_raw_summary_only.csv'));
    await expect(page.locator(q('import-error-list'))).toContainText('No accounts found');
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('7 account type defaults to SAVINGS', async ({ page }) => {
    await uploadAccounts(page, D('accounts_raw_blank_type.csv'));
    const table = page.locator(q('import-preview-table'));
    await expect(table).toContainText('SAVINGS');
    await expect(table).toContainText('CHECKING');
    await uploadAccounts(page, SAMPLE);
    await expect(page.locator(q('import-preview-table'))).toContainText('SAVINGS');
  });

  test('8 invalid mapping file blocks confirm, recovers when removed', async ({ page }) => {
    await importAccounts(page, D('accounts_financeapp_valid.csv')); // creates 2026-09-30 snapshot
    fs.mkdirSync(path.dirname(MAPPING), { recursive: true });
    fs.writeFileSync(MAPPING, '{"BAD": "x"}');
    await uploadAccounts(page, SAMPLE);
    await page.click(q('import-confirm-button'));
    await expect(page.locator(q('import-confirm-error'))).toBeVisible();
    expect(snapshotFiles('2026-10-10')).toHaveLength(0);
    expect(fs.readFileSync(MAPPING, 'utf-8')).toBe('{"BAD": "x"}');

    fs.rmSync(MAPPING);
    await page.click(q('import-confirm-button'));
    await page.waitForURL(/\/accounts/);
    expect(fs.existsSync(MAPPING)).toBe(true);
  });

  test('9 other formats rejected as Accounts', async ({ page }) => {
    for (const f of ['portfolio_ibkr_valid_2026-11-30.csv', 'trades_flex_valid_small.csv']) {
      await uploadAccounts(page, D(f));
      const err = page.locator(q('import-format-error'));
      await expect(err).toContainText('Bank accounts sheet');
      await expect(err).toContainText('Finance App accounts CSV');
    }
  });

  test('10 accounts page has no own import link, no upload form', async ({ page }) => {
    await importAccounts(page, D('accounts_financeapp_valid.csv'));
    await expect(page.locator(q('accounts-import-form'))).toHaveCount(0);
    await expect(page.locator(q('sort-bankName'))).toBeVisible();
    await expect(page.locator(q('accounts-total-balance'))).toBeVisible();
    await page.fill(q('filter-bankName-input'), 'Chase');
    await page.click(q('filter-submit-button'));
    await expect(page.locator('[data-testid^="account-row-"]')).toHaveCount(1);
    await expect(page.locator(q('snapshot-date-select'))).toBeVisible();
    await expect(page.locator(q('accounts-import-link'))).toHaveCount(0);
  });
});
