import { test, expect, Page } from '@playwright/test';
import * as fs from 'fs';
import * as os from 'os';
import * as path from 'path';
import { login } from './helpers/auth';

// #35: holdings carry a platform; IBKR stays the only source and everything looks as before.

test.describe.configure({ mode: 'serial' });

const DATA_DIR = path.join(os.homedir(), '.finance-app', 'data');
const SAMPLES = path.join(__dirname, '..', 'sample_data');
const DATA = path.join(__dirname, '..', 'data');
const FLEX = path.join(SAMPLES, 'OpenPositionsFlexMyFInAppv1_sanitised.csv');
const ACTIVITY = path.join(DATA, 'portfolio_ibkr_valid_2026-11-30.csv');

const BARE_ID = '2026-12-30';
const STAMPED_ID = '2026-12-04_20261225T143012345';

function clearPortfolioFiles(): void {
  fs.mkdirSync(DATA_DIR, { recursive: true });
  fs.readdirSync(DATA_DIR)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f) || f === 'trades.csv')
    .forEach(f => fs.unlinkSync(path.join(DATA_DIR, f)));
}

function positionFiles(): string[] {
  return fs.readdirSync(DATA_DIR).filter(f => /^ibkr-positions-.*\.csv$/.test(f));
}

async function importFile(page: Page, file: string): Promise<void> {
  await page.goto('/import');
  await page.setInputFiles('[data-testid="import-file-input"]', file);
  await page.click('[data-testid="import-upload-button"]');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForURL(/\/portfolio/);
}

/** All Platform cells of the holdings table, located by column header text. */
async function platformCells(page: Page): Promise<string[]> {
  const table = page.getByTestId('portfolio-holdings-table');
  const index = (await table.locator('thead th').allTextContents()).map(h => h.trim()).indexOf('Platform');
  expect(index, 'Platform column').toBeGreaterThanOrEqual(0);
  return (await table.locator('tbody tr').locator(`td:nth-child(${index + 1})`).allTextContents())
    .map(t => t.trim());
}

test.describe('#35 — platform-neutral holdings', () => {
  test.beforeAll(() => clearPortfolioFiles());
  test.afterAll(() => clearPortfolioFiles());
  test.beforeEach(async ({ page }) => { await login(page); });

  test('Flex Query import: every holding shows platform IBKR', async ({ page }) => {
    await importFile(page, FLEX);
    const cells = await platformCells(page);
    expect(cells.length).toBeGreaterThan(0);
    for (const c of cells) expect(c).toBe('IBKR');
    expect(positionFiles()).toHaveLength(1);
  });

  test('Activity Statement import: every holding shows platform IBKR', async ({ page }) => {
    await importFile(page, ACTIVITY);
    // The Flex import has the later report date and is the default; select this one by id.
    const file = positionFiles().find(f => f.startsWith('ibkr-positions-2026-11-30'));
    expect(file, 'stored Activity Statement import').toBeTruthy();
    const id = file!.replace(/^ibkr-positions-/, '').replace(/\.csv$/, '');
    await page.goto(`/portfolio?importId=${encodeURIComponent(id)}`);
    const cells = await platformCells(page);
    expect(cells.length).toBeGreaterThan(0);
    for (const c of cells) expect(c).toBe('IBKR');
    await expect(page.getByTestId('portfolio-holdings-table')).toContainText('AAPL');
  });

  test('pre-existing bare-date and stamped files load as IBKR and stay unchanged', async ({ page }) => {
    // Use a file the app itself stored as the fixture, so the format is today's.
    const stored = positionFiles().sort();
    expect(stored.length).toBeGreaterThan(0);
    const content = fs.readFileSync(path.join(DATA_DIR, stored[stored.length - 1]));
    const bare = path.join(DATA_DIR, `ibkr-positions-${BARE_ID}.csv`);
    const stamped = path.join(DATA_DIR, `ibkr-positions-${STAMPED_ID}.csv`);
    fs.writeFileSync(bare, content);
    fs.writeFileSync(stamped, content);
    const mtimes = [bare, stamped].map(f => fs.statSync(f).mtimeMs);

    for (const id of [BARE_ID, STAMPED_ID]) {
      await page.goto(`/portfolio?importId=${encodeURIComponent(id)}`);
      await expect(page.getByTestId('portfolio-import-select')).toHaveValue(id);
      const cells = await platformCells(page);
      expect(cells.length, id).toBeGreaterThan(0);
      for (const c of cells) expect(c, id).toBe('IBKR');
    }

    expect(fs.readFileSync(bare).equals(content)).toBe(true);
    expect(fs.readFileSync(stamped).equals(content)).toBe(true);
    expect([bare, stamped].map(f => fs.statSync(f).mtimeMs)).toEqual(mtimes);
  });
});
