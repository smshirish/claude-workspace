import { expect, Page } from '@playwright/test';

const q = (id: string) => '[data-testid="' + id + '"]';

/** Import page → select Accounts → upload (stops at the preview). */
export async function uploadAccounts(page: Page, filePath: string, type = 'ACCOUNTS'): Promise<void> {
  await page.goto('/import');
  await page.selectOption(q('import-datatype-select'), type);
  await page.setInputFiles(q('import-file-input'), filePath);
  await page.click(q('import-upload-button'));
}

/** Import page → select Accounts → upload → Confirm; waits for the Accounts page. */
export async function importAccounts(page: Page, filePath: string): Promise<void> {
  await uploadAccounts(page, filePath);
  await expect(page.locator(q('import-confirm-button'))).toBeEnabled();
  await page.click(q('import-confirm-button'));
  await page.waitForURL(/\/accounts/);
}
