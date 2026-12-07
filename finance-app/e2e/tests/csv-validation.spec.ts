import { test, expect, Page } from '@playwright/test';
import * as path from 'path';
import * as os from 'os';
import * as fs from 'fs';
import { login } from './helpers/auth';
import { clearAccountSnapshots, submitAccountsFile } from './helpers/importAccounts';
import {
  VALID_CSV,
  MISSING_COLUMN_CSV,
  EXTRA_COLUMN_CSV,
  WRONG_ORDER_CSV,
  TYPO_COLUMN_CSV,
  BAD_ACCOUNT_TYPE_ROW1_CSV,
  BLANK_BANK_NAME_ROW2_CSV,
  BAD_BALANCE_ROW1_CSV,
  MULTI_ROW_ERRORS_CSV,
  MIXED_VALID_INVALID_CSV,
} from './helpers/csvFixtures';

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

const q = (id: string) => '[data-testid="' + id + '"]';

/** Writes content to a temp file and returns its absolute path. */
function writeTempCsv(content: string): string {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'finance-e2e-'));
  const filePath = path.join(dir, 'accounts.csv');
  fs.writeFileSync(filePath, content, 'utf-8');
  return filePath;
}

/** Imports a CSV through the Import page (confirms only when the preview is valid). */
async function importCsv(page: Page, csvContent: string): Promise<void> {
  const filePath = writeTempCsv(csvContent);
  await submitAccountsFile(page, filePath);
  fs.unlinkSync(filePath);
  fs.rmdirSync(path.dirname(filePath));
}

/** Imports one valid row, then a rejected file; the snapshot must still hold that one row. */
async function expectNoImport(page: Page, rejectedCsv: string): Promise<void> {
  await importCsv(page, VALID_CSV.split('\n').slice(0, 2).join('\n')); // header + 1 data row
  const asOfDate = new URL(page.url()).searchParams.get('asOfDate');
  const rows = page.locator(q('accounts-table') + ' tbody tr');
  await expect(rows).toHaveCount(1);

  await importCsv(page, rejectedCsv);

  await page.goto('/accounts?asOfDate=' + asOfDate);
  await expect(rows).toHaveCount(1);
}

// ---------------------------------------------------------------------------
// F3 — CSV Schema Validation (a bad header is now an unrecognised format)
// ---------------------------------------------------------------------------

test.describe('F3 — CSV Schema Validation', () => {
  test.beforeEach(async ({ page }) => {
    await login(page);
  });

  for (const [name, csv] of [
    ['E2E-S1: Missing column', MISSING_COLUMN_CSV],
    ['E2E-S3: Wrong column order', WRONG_ORDER_CSV],
    ['E2E-S4: Column name typo', TYPO_COLUMN_CSV],
  ]) {
    test(name + ' shows the unrecognised-format error', async ({ page }) => {
      await importCsv(page, csv);

      await expect(page.locator(q('import-format-error'))).toContainText('Finance App accounts CSV');
      await expect(page.locator(q('import-error-list'))).toHaveCount(0);
      await expect(page.locator(q('import-confirm-button'))).toHaveCount(0);
    });
  }

  test('E2E-S2: Extra trailing column is accepted and import succeeds', async ({ page }) => {
    await importCsv(page, VALID_CSV);
    await importCsv(page, EXTRA_COLUMN_CSV);

    await expect(page).toHaveURL(/\/accounts/);
    await expect(page.locator(q('accounts-table') + ' tbody tr')).toHaveCount(2);
  });

  test('E2E-S5: Schema error does not import any rows', async ({ page }) => {
    await expectNoImport(page, MISSING_COLUMN_CSV);
  });
});

// ---------------------------------------------------------------------------
// F4 — CSV Row-Level Validation (errors are keyed by file line: data row 1 = line 2)
// ---------------------------------------------------------------------------

test.describe('F4 — CSV Row-Level Validation', () => {
  test.beforeEach(async ({ page }) => {
    await login(page);
  });

  test('E2E-R1: Invalid accountType names MORTGAGE and the allowed values', async ({ page }) => {
    await importCsv(page, BAD_ACCOUNT_TYPE_ROW1_CSV);

    const error = page.locator(q('import-error-2-Account Type'));
    await expect(error).toContainText('MORTGAGE');
    await expect(error).toContainText(/CHECKING|SAVINGS|CREDIT|INVESTMENT/);
  });

  test('E2E-R2: Blank bankName on data row 2 is reported as required', async ({ page }) => {
    await importCsv(page, BLANK_BANK_NAME_ROW2_CSV);

    await expect(page.locator(q('import-error-3-Bank Name'))).toContainText(/required|blank/i);
  });

  test('E2E-R3: Unparseable balance is reported on the Balance column', async ({ page }) => {
    await importCsv(page, BAD_BALANCE_ROW1_CSV);

    await expect(page.locator(q('import-error-2-Balance'))).toBeVisible();
    await expect(page.locator(q('import-confirm-button'))).toBeDisabled();
  });

  test('E2E-R4: Errors from multiple rows are all collected', async ({ page }) => {
    await importCsv(page, MULTI_ROW_ERRORS_CSV);

    await expect(page.locator(q('import-error-list') + ' li')).toHaveCount(3);
    await expect(page.locator('.import-row--error')).toHaveCount(3);
  });

  test('E2E-R5: Mixed valid/invalid rows flag only the invalid row', async ({ page }) => {
    await importCsv(page, MIXED_VALID_INVALID_CSV);

    await expect(page.locator('[data-testid^="import-error-3-"]')).toBeVisible();
    await expect(page.locator('[data-testid^="import-error-2-"]')).toHaveCount(0);
  });

  test('E2E-R6: Row errors do not import any rows', async ({ page }) => {
    await expectNoImport(page, BAD_ACCOUNT_TYPE_ROW1_CSV);
  });
});

test.afterAll(() => clearAccountSnapshots());
