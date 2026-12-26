import { expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';

const q = (id: string) => '[data-testid="' + id + '"]';

/** A path, or a file built in memory. */
type UploadFile = Parameters<Page['setInputFiles']>[1];

/** Import page → select Accounts → upload (stops at the preview). */
export async function uploadAccounts(page: Page, filePath: UploadFile, type = 'ACCOUNTS'): Promise<void> {
  await page.goto('/import');
  await page.selectOption(q('import-datatype-select'), type);
  await page.setInputFiles(q('import-file-input'), filePath);
  await page.click(q('import-upload-button'));
}

/**
 * Upload, then Confirm only if the preview is valid. Invalid files leave the page on the Import
 * preview / format error so the caller can assert on it.
 */
export async function submitAccountsFile(page: Page, filePath: string): Promise<void> {
  await Promise.all([
    page.waitForResponse((r) => r.url().includes('/import/preview')),
    uploadAccounts(page, filePath),
  ]);
  await page.waitForLoadState('networkidle');
  const confirm = page.locator(q('import-confirm-button'));
  if ((await confirm.count()) > 0 && (await confirm.isEnabled())) {
    await confirm.click();
    await page.waitForURL(/\/accounts/);
    await page.waitForLoadState('networkidle');
  }
}

/** Import page → select Accounts → upload → Confirm; waits for the Accounts page. */
export async function importAccounts(page: Page, filePath: UploadFile): Promise<void> {
  await uploadAccounts(page, filePath);
  await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
  await page.click(q('import-confirm-button'));
  await page.waitForURL(/\/accounts/);
}

/** Delete account snapshots (accounts_*.csv) so later specs (Portfolio, Import) start without them. */
export function clearAccountSnapshots(): void {
  const dir = path.join(os.homedir(), '.finance-app', 'data');
  if (!fs.existsSync(dir)) return;
  fs.readdirSync(dir)
    .filter((f) => /^accounts_.*\.csv$/.test(f))
    .forEach((f) => fs.unlinkSync(path.join(dir, f)));
}
