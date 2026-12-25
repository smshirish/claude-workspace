import { test, expect, Page } from '@playwright/test';
import { login } from './helpers/auth';
import { submitAccountsFile } from './helpers/importAccounts';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';

// Snapshot storage used by the running backend (application.yml: finance.storage.accounts-file)
const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');

function clearSnapshots(): void {
  if (!fs.existsSync(DATA_DIR)) return;
  for (const f of fs.readdirSync(DATA_DIR)) {
    if (/^accounts_.*\.csv$/.test(f)) fs.unlinkSync(path.join(DATA_DIR, f));
  }
}

function writeTempCsv(content: string): string {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'finance-e2e-'));
  const filePath = path.join(dir, 'accounts.csv');
  fs.writeFileSync(filePath, content, 'utf-8');
  return filePath;
}

async function importCsv(page: Page, csvContent: string): Promise<void> {
  const filePath = writeTempCsv(csvContent);
  await submitAccountsFile(page, filePath);
  fs.rmSync(path.dirname(filePath), { recursive: true });
}

const HEADER = 'bankName,accountNumber,accountType,balance,currency,asOfDate';

const SNAPSHOT_V1_CSV = [
  HEADER,
  'Chase,000111222,CHECKING,100.00,USD,2026-08-31',
  'Wells Fargo,333444555,SAVINGS,200.00,USD,2026-08-31',
  'Citi,666777888,CREDIT,300.00,USD,2026-08-31',
].join('\n');

const SNAPSHOT_V2_CSV = [
  HEADER,
  'Chase,000111222,CHECKING,150.00,USD,2026-09-30',
  'Ally,999888777,SAVINGS,400.00,USD,2026-09-30',
].join('\n');

const REIMPORT_V1_CSV = [
  HEADER,
  'Chase,000111222,CHECKING,110.00,USD,2026-08-31',
  'Citi,666777888,CREDIT,310.00,USD,2026-08-31',
].join('\n');

const MIXED_DATE_CSV = [
  HEADER,
  'Chase,000111222,CHECKING,100.00,USD,2026-08-31',
  'Ally,999888777,SAVINGS,400.00,USD,2026-09-30',
].join('\n');

const rows = (page: Page) => page.locator('[data-testid="accounts-table"] tbody tr');
const select = (page: Page) => page.locator('[data-testid="snapshot-date-select"]');
// Option values are import ids: <asOfDate>_<imported-at stamp> (#34). Newest import of a date comes first.
const importOf = (date: string) => new RegExp('^' + date + '_');
const optionsOf = (page: Page, date: string) => select(page).locator(`option[value^="${date}_"]`);
async function selectImport(page: Page, date: string, nth = 0): Promise<void> {
  const id = await optionsOf(page, date).nth(nth).getAttribute('value');
  await select(page).selectOption(id!);
  await page.waitForURL(url => url.searchParams.get('importId') === id);
}

async function importV1andV2(page: Page): Promise<void> {
  await importCsv(page, SNAPSHOT_V1_CSV);
  await importCsv(page, SNAPSHOT_V2_CSV);
}

test.describe.configure({ mode: 'serial' });

test.beforeEach(async ({ page }) => {
  clearSnapshots();
  await login(page);
});

test.afterAll(() => clearSnapshots());

test.describe('Snapshot import', () => {
  test('E2E-1: Import first snapshot shows success banner and 3 rows', async ({ page }) => {
    await importCsv(page, SNAPSHOT_V1_CSV);
    await expect(page.locator('[data-testid="import-success-banner"]')).toContainText('3 accounts for 2026-08-31');
    await expect(rows(page)).toHaveCount(3);
  });

  test('E2E-2: Second snapshot with different date is pre-selected', async ({ page }) => {
    await importV1andV2(page);
    await expect(page.locator('[data-testid="import-success-banner"]')).toContainText('2 accounts for 2026-09-30');
    await expect(select(page)).toBeVisible();
    await expect(select(page)).toHaveValue(importOf('2026-09-30'));
    await expect(rows(page)).toHaveCount(2);
  });

  test('E2E-3: Re-import of an existing date keeps both imports', async ({ page }) => {
    await importV1andV2(page);
    await importCsv(page, REIMPORT_V1_CSV);
    await expect(page.locator('[data-testid="import-success-banner"]')).toContainText('2 accounts for 2026-08-31');
    await selectImport(page, '2026-08-31');
    await page.waitForLoadState('networkidle');
    await expect(rows(page)).toHaveCount(2);
    await expect(optionsOf(page, '2026-08-31')).toHaveCount(2);
    await selectImport(page, '2026-08-31', 1);
    await expect(rows(page)).toHaveCount(3);
  });

  test('E2E-4: Mixed asOfDates are rejected and no snapshot is written', async ({ page }) => {
    await importCsv(page, MIXED_DATE_CSV);
    await expect(page.locator('[data-testid="import-error-3-As Of Date"]')).toBeVisible();
    await expect(page.locator('[data-testid="import-confirm-button"]')).toBeDisabled();
    await page.goto('/accounts');
    await expect(select(page)).toHaveCount(0);
  });
});

test.describe('Snapshot selection', () => {
  test('E2E-5: No snapshots shows empty state and no selector', async ({ page }) => {
    await page.goto('/accounts');
    await expect(select(page)).toHaveCount(0);
    await expect(page.locator('[data-testid="accounts-empty-state"]')).toBeVisible();
  });

  test('E2E-6: Latest snapshot is shown by default', async ({ page }) => {
    await importV1andV2(page);
    await page.goto('/accounts');
    await expect(select(page)).toHaveValue(importOf('2026-09-30'));
    await expect(rows(page)).toHaveCount(2);
  });

  test('E2E-7: Selecting an older snapshot shows its accounts', async ({ page }) => {
    await importV1andV2(page);
    await page.goto('/accounts');
    await selectImport(page, '2026-08-31');
    await page.waitForLoadState('networkidle');
    await expect(rows(page)).toHaveCount(3);
    await expect(select(page)).toHaveValue(importOf('2026-08-31'));
  });

  test('E2E-8: asOfDate URL param selects the snapshot', async ({ page }) => {
    await importV1andV2(page);
    await page.goto('/accounts?asOfDate=2026-08-31');
    await expect(select(page)).toHaveValue(importOf('2026-08-31'));
    await expect(rows(page)).toHaveCount(3);
  });

  test('E2E-9: Invalid asOfDate URL param falls back to latest', async ({ page }) => {
    await importCsv(page, SNAPSHOT_V2_CSV);
    await page.goto('/accounts?asOfDate=not-a-date');
    await expect(select(page)).toHaveValue(importOf('2026-09-30'));
    await expect(rows(page)).toHaveCount(2);
    await expect(page.locator('[data-testid="accounts-import-error"]')).toHaveCount(0);
  });

  test('E2E-10: Switching import keeps the active filter', async ({ page }) => {
    await importV1andV2(page);
    await page.goto('/accounts?bankName=Chase');
    await expect(rows(page)).toHaveCount(1);
    await selectImport(page, '2026-08-31');
    await page.waitForLoadState('networkidle');
    await expect(page.locator('[data-testid="filter-bankName-input"]')).toHaveValue('Chase');
    await expect(rows(page)).toHaveCount(1);
    await expect(rows(page).first()).toContainText('100.00'); // Chase in the 2026-08-31 import; 150.00 in the later one
  });

  test('E2E-11: Sort link preserves the import', async ({ page }) => {
    await importV1andV2(page);
    await page.goto('/accounts?asOfDate=2026-08-31');
    await page.click('[data-testid="sort-bankName"]');
    await page.waitForLoadState('networkidle');
    expect(page.url()).toContain('importId=2026-08-31_');
    await expect(select(page)).toHaveValue(importOf('2026-08-31'));
    const banks = await page.locator('[data-testid="accounts-table"] tbody tr td:first-child').allTextContents();
    expect(banks.map(b => b.trim())).toEqual(['Chase', 'Citi', 'Wells Fargo']);
  });

  test('E2E-12: Clear filter link preserves the import', async ({ page }) => {
    await importV1andV2(page);
    await page.goto('/accounts?asOfDate=2026-08-31&bankName=Chase');
    await expect(rows(page)).toHaveCount(1);
    await page.click('[data-testid="filter-clear-link"]');
    await page.waitForLoadState('networkidle');
    expect(page.url()).toContain('importId=2026-08-31_');
    await expect(rows(page)).toHaveCount(3);
  });
});
