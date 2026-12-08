import { test, expect, Page } from '@playwright/test';
import { login } from './helpers/auth';
import { clearAccountSnapshots, submitAccountsFile } from './helpers/importAccounts';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function writeTempCsv(content: string): string {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'finance-e2e-'));
  const filePath = path.join(dir, 'accounts.csv');
  fs.writeFileSync(filePath, content, 'utf-8');
  return filePath;
}

async function importCsv(page: Page, csvContent: string): Promise<void> {
  const filePath = writeTempCsv(csvContent);
  await submitAccountsFile(page, filePath);
  fs.unlinkSync(filePath);
  fs.rmdirSync(path.dirname(filePath));
}

// ---------------------------------------------------------------------------
// Fixtures
// ---------------------------------------------------------------------------

// 3 rows with valid past ISO asOfDate values; balance ASC: Chase(100) first
const VALID_ASOFDATE_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  'Chase,000111222,CHECKING,100.00,USD,2026-08-31',
  'Wells Fargo,333444555,SAVINGS,200.00,USD,2026-08-31',
  'Citi,666777888,CREDIT,300.00,USD,2026-08-31',
].join('\n');

// Header has only 5 columns — asOfDate absent (Tier-1 schema error)
const MISSING_ASOFDATE_COLUMN_CSV = [
  'bankName,accountNumber,accountType,balance,currency',
  'Chase,000111222,CHECKING,100.00,USD',
].join('\n');

// Row 1 asOfDate blank (Tier-2 row error)
const BLANK_ASOFDATE_ROW1_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  'Chase,000111222,CHECKING,100.00,USD,',
].join('\n');

// Row 1 asOfDate in non-ISO format (Tier-2 row error)
const INVALID_DATE_FORMAT_ROW1_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  'Chase,000111222,CHECKING,100.00,USD,31/08/2026',
].join('\n');

// Row 1 asOfDate strictly in the future (Tier-2 row error)
const FUTURE_DATE_ROW1_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  'Chase,000111222,CHECKING,100.00,USD,2099-01-01',
].join('\n');

// ---------------------------------------------------------------------------
// As Of Date column
// ---------------------------------------------------------------------------

test.describe('As Of Date column', () => {
  test.beforeEach(async ({ page }) => {
    await login(page);
  });

  // E2E-1: Valid 6-col import → As Of Date header visible; first row shows correct date
  test('E2E-1: Valid import shows As Of Date column header and correct date in first row', async ({ page }) => {
    await importCsv(page, VALID_ASOFDATE_CSV);
    await page.waitForURL(/\/accounts(\?.*)?$/);

    await expect(page.locator('[data-testid="column-asOfDate"]')).toBeVisible();

    // Balance ASC default: Chase (100.00) is first; its asOfDate = 2026-08-31, shown as dd.MM.yyyy (ADR-0007)
    const asOfDateCell = page.locator('[data-testid^="account-asOfDate-"]').first();
    await expect(asOfDateCell).toHaveText('31.08.2026');
  });

  // E2E-2: Missing asOfDate column → unrecognised format; no new rows imported
  test('E2E-2: Missing asOfDate column is an unrecognised format', async ({ page }) => {
    // Establish a known baseline: exactly 1 account
    await importCsv(page, [
      'bankName,accountNumber,accountType,balance,currency,asOfDate',
      'Chase,111000222,CHECKING,50.00,USD,2026-08-31',
    ].join('\n'));
    await page.waitForURL(/\/accounts(\?.*)?$/);
    const preCount = await page.locator('[data-testid="accounts-table"] tbody tr').count();

    await importCsv(page, MISSING_ASOFDATE_COLUMN_CSV);

    await expect(page.locator('[data-testid="import-format-error"]')).toBeVisible();
    await expect(page.locator('[data-testid="import-error-list"]')).toHaveCount(0);
    await page.goto('/accounts?asOfDate=2026-08-31');
    // Table still shows the pre-import rows — schema error does not wipe existing accounts
    const postCount = await page.locator('[data-testid="accounts-table"] tbody tr').count();
    expect(postCount).toBe(preCount);
  });

  // E2E-3..5: bad asOfDate on file line 2 → error on that line, column As Of Date
  for (const [name, csv] of [
    ['E2E-3: Blank', BLANK_ASOFDATE_ROW1_CSV],
    ['E2E-4: Non-ISO', INVALID_DATE_FORMAT_ROW1_CSV],
    ['E2E-5: Future', FUTURE_DATE_ROW1_CSV],
  ]) {
    test(name + ' asOfDate shows an As Of Date error', async ({ page }) => {
      await importCsv(page, csv);

      await expect(page.locator('[data-testid="import-error-2-As Of Date"]')).toBeVisible();
      await expect(page.locator('[data-testid="import-confirm-button"]')).toBeDisabled();
    });
  }

  // E2E-6: After valid import, tfoot total is correct and footer row has 4 physical <td>s
  test('E2E-6: Total balance shows correct sum and tfoot has correct cell count', async ({ page }) => {
    await importCsv(page, VALID_ASOFDATE_CSV);
    await page.waitForURL(/\/accounts(\?.*)?$/);

    // Total = 100 + 200 + 300 = 600.00
    await expect(page.locator('[data-testid="accounts-total-balance"]')).toHaveText('600.00');

    // tfoot row: colspan-3 Total cell + balance cell + empty currency cell + empty asOfDate cell = 4 physical tds
    const tfootTds = page.locator('[data-testid="accounts-table"] tfoot tr td');
    await expect(tfootTds).toHaveCount(4);
  });
});

test.afterAll(() => clearAccountSnapshots());
