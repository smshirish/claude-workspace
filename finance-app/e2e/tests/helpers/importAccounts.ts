import { expect, Page } from '@playwright/test';

const q = (id: string) => '[data-testid="' + id + '"]';

/** Import page → select Accounts → upload (stops at the preview). */
export async function uploadAccounts(page: Page, filePath: string, type = 'ACCOUNTS'): Promise<void> {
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
export async function importAccounts(page: Page, filePath: string): Promise<void> {
  await uploadAccounts(page, filePath);
  await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
  await page.click(q('import-confirm-button'));
  await page.waitForURL(/\/accounts/);
}
