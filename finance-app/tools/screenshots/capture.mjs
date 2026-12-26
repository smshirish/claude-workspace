/**
 * Finance App — per-feature screenshot capture tool.
 *
 * Usage:
 *   npm install          (first time only)
 *   node capture.mjs     (app must be running on the APP_PORT in app.env)
 *
 * Output: output/<feature>/<nn>_<description>.png
 *
 * Credentials: admin / $ADMIN_PASSWORD (run via: source bin/env.sh)
 */

import { chromium } from 'playwright';
import * as fs from 'fs';
import * as path from 'path';
import * as os from 'os';
import { fileURLToPath } from 'url';

// Port comes from finance-app/app.env (single source of truth)
const APP_PORT = fs.readFileSync(
  path.join(fileURLToPath(import.meta.url), '..', '..', '..', 'app.env'), 'utf8',
).match(/^APP_PORT=(\d+)/m)[1];
const BASE_URL = `http://localhost:${APP_PORT}`;
const OUT_DIR = path.join(fileURLToPath(import.meta.url), '..', 'output');

// ── CSV fixture ─────────────────────────────────────────────────────────────
// Four accounts across three banks — enough to demonstrate every feature.
const FIXTURE_CSV = [
  'bankName,accountNumber,accountType,balance,currency,asOfDate',
  'Chase,000111222,SAVINGS,100.00,USD,2026-08-31',
  'Chase,333444555,CHECKING,200.00,USD,2026-08-31',
  'Ally,666777888,SAVINGS,300.00,USD,2026-08-31',
  'BOFA,999888777,CHECKING,150.00,USD,2026-08-31',
].join('\n');

// ── Helpers ──────────────────────────────────────────────────────────────────

function ensureDir(dir) {
  fs.mkdirSync(dir, { recursive: true });
}

function writeTempCsv(content) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'finance-screenshots-'));
  const file = path.join(dir, 'accounts.csv');
  fs.writeFileSync(file, content, 'utf-8');
  return { file, cleanup: () => { fs.unlinkSync(file); fs.rmdirSync(dir); } };
}

async function login(page) {
  await page.goto(`${BASE_URL}/login`);
  await page.fill('input[name="username"]', 'admin');
  await page.fill('input[name="password"]', process.env.ADMIN_PASSWORD);
  await page.click('button[type="submit"]');
  await page.waitForLoadState('networkidle');
}

// Accounts are imported via the Import page (the Accounts-page upload form was removed in #22).
async function importCsv(page, content) {
  const { file, cleanup } = writeTempCsv(content);
  await page.goto(`${BASE_URL}/import`);
  await page.selectOption('[data-testid="import-datatype-select"]', 'ACCOUNTS');
  await page.setInputFiles('[data-testid="import-file-input"]', file);
  await page.click('[data-testid="import-upload-button"]');
  await page.waitForLoadState('networkidle');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForLoadState('networkidle');
  cleanup();
}

async function shot(page, dir, name) {
  await page.waitForTimeout(300);
  await page.screenshot({ path: path.join(dir, name), fullPage: true });
  console.log(`  saved ${name}`);
}

// ── Feature capture functions ────────────────────────────────────────────────

async function captureColumnSorting(page) {
  const dir = path.join(OUT_DIR, 'A_column_sorting');
  ensureDir(dir);
  console.log('\n[A] Column Sorting');

  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '01_default_balance_asc.png');

  await page.click('[data-testid="sort-bankName"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '02_bank_name_asc.png');

  await page.click('[data-testid="sort-bankName"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '03_bank_name_desc.png');

  await page.click('[data-testid="sort-accountType"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '04_account_type_asc.png');
}

async function captureFilterBar(page) {
  const dir = path.join(OUT_DIR, 'B_filter_bar');
  ensureDir(dir);
  console.log('\n[B] Filter Bar');

  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '01_unfiltered.png');

  await page.fill('[data-testid="filter-bankName-input"]', 'chase');
  await page.click('[data-testid="filter-submit-button"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '02_filtered_chase.png');

  await page.fill('[data-testid="filter-bankName-input"]', 'NOMATCHING');
  await page.click('[data-testid="filter-submit-button"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '03_no_results.png');

  await page.click('[data-testid="filter-clear-link"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '04_cleared.png');

  // Filter + sort combination
  await page.fill('[data-testid="filter-bankName-input"]', 'chase');
  await page.click('[data-testid="filter-submit-button"]');
  await page.waitForLoadState('networkidle');
  await page.click('[data-testid="sort-accountType"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '05_filter_and_sort.png');
}

async function captureFilteredTotal(page) {
  const dir = path.join(OUT_DIR, 'C_filtered_total');
  ensureDir(dir);
  console.log('\n[C] Filtered Total');

  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '01_total_all_accounts.png');

  await page.fill('[data-testid="filter-bankName-input"]', 'chase');
  await page.click('[data-testid="filter-submit-button"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '02_total_filtered_chase.png');

  await page.fill('[data-testid="filter-bankName-input"]', 'NOMATCHING');
  await page.click('[data-testid="filter-submit-button"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '03_total_hidden_on_empty.png');
}

async function captureAsOfDate(page) {
  const dir = path.join(OUT_DIR, 'D_as_of_date');
  ensureDir(dir);
  console.log('\n[D] As Of Date');

  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '01_as_of_date_column.png');
}

async function captureFeatureE(page) {
  const dir = path.join(OUT_DIR, 'E_snapshot_versioning');
  ensureDir(dir);
  console.log('\n[E] Snapshot Versioning');
  const header = 'bankName,accountNumber,accountType,balance,currency,asOfDate';
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  const clearSnapshots = () => fs.existsSync(dataDir) && fs.readdirSync(dataDir)
    .filter(f => /^accounts_.*\.csv$/.test(f)).forEach(f => fs.unlinkSync(path.join(dataDir, f)));

  clearSnapshots();
  await importCsv(page, FIXTURE_CSV);
  await shot(page, dir, '01_import_success.png');

  await importCsv(page, [header,
    'Chase,000111222,SAVINGS,120.00,USD,2026-09-30',
    'Ally,666777888,SAVINGS,350.00,USD,2026-09-30'].join('\n'));
  await shot(page, dir, '02_multi_snapshot_dropdown.png');

  await page.locator('[data-testid="snapshot-date-select"]').selectOption('2026-08-31');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '03_older_snapshot_selected.png');

  clearSnapshots();
  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '04_no_snapshots_empty_state.png');

  await importCsv(page, [header,
    'Chase,000111222,SAVINGS,100.00,USD,2026-08-31',
    'Ally,666777888,SAVINGS,300.00,USD,2026-09-30'].join('\n'));
  await shot(page, dir, '05_mixed_date_error.png');

  await importCsv(page, FIXTURE_CSV);   // leave fixture data in place
}

async function capturePortfolio(page) {
  const dir = path.join(OUT_DIR, 'F_portfolio');
  ensureDir(dir);
  console.log('\n[F] Portfolio');

  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  const clearIbkr = () => fs.existsSync(dataDir) && fs.readdirSync(dataDir)
    .filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f)).forEach(f => fs.unlinkSync(path.join(dataDir, f)));

  const VALID_IBKR_CSV = [
    '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
    '"Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1400.00","150.00","1500.00","100.00","2026-11-30"',
    '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
    '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
  ].join('\n');

  // 1. Empty portfolio
  clearIbkr();
  await page.goto(`${BASE_URL}/portfolio`);
  await shot(page, dir, '01_empty_portfolio.png');

  // 2. Portfolio with accounts section populated (upload accounts fixture)
  await importCsv(page, FIXTURE_CSV);
  await page.goto(`${BASE_URL}/portfolio`);
  await shot(page, dir, '02_accounts_only.png');

  // 3. Full portfolio (accounts + IBKR upload)
  const { file: ibkrFile, cleanup: ibkrCleanup } = writeTempCsv(VALID_IBKR_CSV);
  const ibkrPath = ibkrFile.replace('accounts.csv', 'ibkr.csv');
  fs.renameSync(ibkrFile, ibkrPath);
  await page.goto(`${BASE_URL}/portfolio`);
  await page.setInputFiles('[data-testid="portfolio-upload-input"]', ibkrPath);
  await page.click('[data-testid="portfolio-upload-button"]');
  await page.waitForLoadState('networkidle');
  fs.unlinkSync(ibkrPath);
  fs.rmdirSync(path.dirname(ibkrPath));
  await shot(page, dir, '03_full_portfolio.png');

  // 4. Upload error state (missing Open Positions section)
  const badCsv = [
    '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
    '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
  ].join('\n');
  const { file: badFile, cleanup: badCleanup } = writeTempCsv(badCsv);
  const badPath = badFile.replace('accounts.csv', 'bad-ibkr.csv');
  fs.renameSync(badFile, badPath);
  await page.goto(`${BASE_URL}/portfolio`);
  await page.setInputFiles('[data-testid="portfolio-upload-input"]', badPath);
  await page.click('[data-testid="portfolio-upload-button"]');
  await page.waitForLoadState('networkidle');
  fs.unlinkSync(badPath);
  fs.rmdirSync(path.dirname(badPath));
  await shot(page, dir, '04_upload_error.png');

  clearIbkr();
}

async function captureTotalRowStyling(page) {
  const dir = path.join(OUT_DIR, 'G_total_row_styling');
  ensureDir(dir);
  console.log('\n[G] Total row styling (ADR 0001)');

  await importCsv(page, FIXTURE_CSV);   // accounts fixture; IBKR files were cleared by capturePortfolio
  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '01_accounts_total_row.png');

  await page.goto(`${BASE_URL}/portfolio`);
  await shot(page, dir, '02_portfolio_tables.png');
}

async function captureFeatureH(page) {
  const dir = path.join(OUT_DIR, 'H_gui_import');
  ensureDir(dir);
  console.log('\n[H] GUI import');
  const root = path.join(fileURLToPath(import.meta.url), '..', '..', '..', 'e2e');
  const flex = path.join(root, 'sample_data', 'OpenPositionsFlexMyFInAppv1_sanitised.csv');
  const act = path.join(root, 'data', 'portfolio_ibkr_valid_2026-11-30.csv');
  const badNum = path.join(root, 'data', 'portfolio_ibkr_invalid_bad_number.csv');
  const missCol = path.join(root, 'data', 'portfolio_ibkr_invalid_missing_column.csv');
  const noOpen = path.join(root, 'data', 'portfolio_ibkr_invalid_missing_open_positions.csv');
  const up = async (f) => {
    await page.goto(`${BASE_URL}/import`);
    await page.setInputFiles('[data-testid="import-file-input"]', f);
    await page.click('[data-testid="import-upload-button"]');
    await page.waitForLoadState('networkidle');
  };

  await page.goto(`${BASE_URL}/import`);
  await shot(page, dir, '01_import_empty.png');
  await up(flex);
  await shot(page, dir, '02_preview_flex_valid.png');
  await up(act);
  await shot(page, dir, '03_preview_activity_valid.png');
  await up(badNum);
  await shot(page, dir, '04_preview_row_errors.png');
  await up(missCol);
  await shot(page, dir, '05_preview_missing_column.png');
  await up(noOpen);
  await shot(page, dir, '06_unrecognised_format.png');
  await up(flex);
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '07_portfolio_after_import.png');
  await page.goto(`${BASE_URL}/import`);
  await shot(page, dir, '08_nav_import_link.png');
}

async function captureFeatureI(page) {
  const dir = path.join(OUT_DIR, 'I_trade_import');
  ensureDir(dir);
  console.log('\n[I] Trade import');
  const root = path.join(fileURLToPath(import.meta.url), '..', '..', '..', 'e2e');
  const sample = path.join(root, 'sample_data', 'sanitised_sample_TradesFlexMyFInAppv1.csv');
  const multi = path.join(root, 'data', 'trades_flex_invalid_multiple.csv');
  const headerOnly = path.join(root, 'data', 'trades_flex_header_only.csv');
  const act = path.join(root, 'data', 'portfolio_ibkr_valid_2026-11-30.csv');
  const up = async (f) => {
    await page.goto(`${BASE_URL}/import`);
    await page.selectOption('[data-testid="import-datatype-select"]', 'TRADES');
    await page.setInputFiles('[data-testid="import-file-input"]', f);
    await page.click('[data-testid="import-upload-button"]');
    await page.waitForLoadState('networkidle');
  };

  await page.goto(`${BASE_URL}/import`);
  await page.selectOption('[data-testid="import-datatype-select"]', 'TRADES');
  await shot(page, dir, '01_import_trades_selected.png');
  await up(sample);
  await shot(page, dir, '02_preview_trades_valid.png');
  await up(multi);
  await shot(page, dir, '03_preview_trades_errors.png');
  await up(headerOnly);
  await shot(page, dir, '04_no_trades_found.png');
  await up(act);
  await shot(page, dir, '05_unrecognised_format.png');
  await up(sample);
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForLoadState('networkidle');
  await shot(page, dir, '06_portfolio_after_trades.png');
}

async function captureAccountImport(page) {
  const dir = path.join(OUT_DIR, 'J_account_import');
  ensureDir(dir);
  console.log('\n[J] Account import');
  const root = path.join(fileURLToPath(import.meta.url), '..', '..', '..');
  const sample = path.join(root, 'e2e', 'sample_data', 'sanitised_sample_accounts_raw.csv');
  const wrong = path.join(root, 'e2e', 'data', 'portfolio_ibkr_valid_2026-11-30.csv');
  const mapping = path.resolve(root, process.env.MAPPING_FILE);
  const up = async (f) => {
    await page.goto(`${BASE_URL}/import`);
    await page.selectOption('[data-testid="import-datatype-select"]', 'ACCOUNTS');
    await page.setInputFiles('[data-testid="import-file-input"]', f);
    await page.click('[data-testid="import-upload-button"]');
    await page.waitForLoadState('networkidle');
  };
  const confirm = async () => {
    await page.click('[data-testid="import-confirm-button"]');
    await page.waitForLoadState('networkidle');
  };

  await up(sample);
  await shot(page, dir, '01_preview_raw_sheet.png');

  const { file: bad, cleanup } = writeTempCsv([
    'bankName,accountNumber,accountType,balance,currency,asOfDate',
    'Chase,000111222,SAVINGS,NOT_A_NUMBER,USD,2026-08-31',
  ].join('\n'));
  await up(bad);
  cleanup();
  await shot(page, dir, '02_preview_errors.png');

  await up(wrong);
  await shot(page, dir, '03_unrecognised_format.png');

  await up(sample);
  await confirm();
  await shot(page, dir, '04_accounts_after_import.png');

  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '05_accounts_import_link.png');

  // Invalid mapping file makes confirm fail; the original is restored afterwards.
  const original = fs.existsSync(mapping) ? fs.readFileSync(mapping) : null;
  await up(sample);
  try {
    fs.writeFileSync(mapping, '{"BAD":"x"}');
    await confirm();
    await shot(page, dir, '06_confirm_error.png');
  } finally {
    if (original) fs.writeFileSync(mapping, original);
    else fs.rmSync(mapping, { force: true });
  }
}

async function captureDashboard(page) {
  const dir = path.join(OUT_DIR, 'dashboard');
  ensureDir(dir);
  console.log('\n[Dashboard]');

  await page.goto(`${BASE_URL}/dashboard`);
  await shot(page, dir, '01_dashboard.png');
}

async function captureFeatureK(page) {
  const dir = path.join(OUT_DIR, 'K_nav_username');
  ensureDir(dir);
  console.log('\n[K] Nav username');

  const pages = ['dashboard', 'accounts', 'portfolio', 'import'];
  for (const [i, name] of pages.entries()) {
    await page.goto(`${BASE_URL}/${name}`);
    await shot(page, dir, `0${i + 1}_${name}_nav.png`);
  }
}

async function captureFeatureL(page) {
  const dir = path.join(OUT_DIR, 'L_remove_accounts_import_link');
  ensureDir(dir);
  console.log('\n[L] Remove accounts import link');
  const root = path.join(fileURLToPath(import.meta.url), '..', '..', '..');

  await page.goto(`${BASE_URL}/import`);
  await page.selectOption('[data-testid="import-datatype-select"]', 'ACCOUNTS');
  await page.setInputFiles('[data-testid="import-file-input"]',
    path.join(root, 'e2e', 'data', 'accounts_financeapp_valid.csv'));
  await page.click('[data-testid="import-upload-button"]');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForURL(/\/accounts/);
  await shot(page, dir, '01_accounts_after_import_no_link.png');

  await page.click('[data-testid="nav-import-link"]');
  await page.waitForURL(/\/import/);
  await shot(page, dir, '02_import_page_from_menu.png');

  // A filter with no matches renders the empty state without touching stored data.
  await page.goto(`${BASE_URL}/accounts?bankName=NO_SUCH_BANK`);
  await shot(page, dir, '03_accounts_empty_state.png');
}

async function captureFeatureM(page) {
  const dir = path.join(OUT_DIR, 'M_portfolio_fx_platform_columns');
  ensureDir(dir);
  console.log('\n[M] Portfolio FX rate and Platform columns');

  const { file, cleanup } = writeTempCsv([
    '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
    '"Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1400.00","150.00","1500.00","100.00","2026-11-30"',
    '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
    '"Trades","Data","AAPL","2026-11-15 10:30:00","-5","155.00","775.00","-1.00","74.00","USD"',
  ].join('\n'));
  await page.goto(`${BASE_URL}/import`);
  await page.setInputFiles('[data-testid="import-file-input"]', file);
  await page.click('[data-testid="import-upload-button"]');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForURL(/\/portfolio/);
  cleanup();
  await shot(page, dir, '01_portfolio_fx_rate_and_platform.png');
}

async function captureFeatureN(page) {
  const dir = path.join(OUT_DIR, 'N_remove_auth_app_service');
  ensureDir(dir);
  console.log('\n[N] Login unchanged');

  // Separate context so the shared page stays signed in.
  const context = await page.context().browser().newContext({ viewport: { width: 1280, height: 900 } });
  const fresh = await context.newPage();
  await login(fresh);
  await shot(fresh, dir, '01_dashboard_after_login.png');

  await context.clearCookies();
  await fresh.goto(`${BASE_URL}/login`);
  await fresh.fill('input[name="username"]', 'admin');
  await fresh.fill('input[name="password"]', 'definitely-wrong-password');
  await fresh.click('button[type="submit"]');
  await fresh.waitForURL(/\/login\?error/);
  await shot(fresh, dir, '02_login_error.png');
  await context.close();
}

async function captureFeatureO(page) {
  const dir = path.join(OUT_DIR, 'O_screen_formatting');
  ensureDir(dir);
  console.log('\n[O] Screen formatting');

  await importCsv(page, [
    'bankName,accountNumber,accountType,balance,currency,asOfDate',
    'FmtBank,FMT-1,SAVINGS,12345.67,USD,2026-12-05',
    'FmtBank,FMT-2,CHECKING,-1234.5,USD,2026-12-05',
  ].join('\n'));
  await page.goto(`${BASE_URL}/accounts?asOfDate=2026-12-05`);
  await shot(page, dir, '01_accounts_formatting.png');

  const { file, cleanup } = writeTempCsv([
    '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
    '"Open Positions","Data","AAPL","Apple Inc","STK","USD","1500","14000","1500.5","15000.25","-1234.5","2026-12-05"',
    '"Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"',
    '"Trades","Data","AAPL","2026-12-05 14:30:00","-5","1550","7750","-1","1074.5","USD"',
  ].join('\n'));
  await page.goto(`${BASE_URL}/import`);
  await page.setInputFiles('[data-testid="import-file-input"]', file);
  await page.click('[data-testid="import-upload-button"]');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForURL(/\/portfolio/);
  cleanup();
  await shot(page, dir, '02_portfolio_formatting.png');

  for (const [i, name] of ['dashboard', 'import'].entries()) {
    await page.goto(`${BASE_URL}/${name}`);
    await shot(page, dir, `0${i + 3}_${name}_title.png`);
  }
}

async function captureFeatureP(page) {
  const dir = path.join(OUT_DIR, 'P_ibkr_fx_rates');
  ensureDir(dir);
  console.log('\n[P] IBKR FX rates');
  const samples = path.join(fileURLToPath(import.meta.url), '..', '..', '..', 'e2e', 'sample_data');
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  const saved = ['FxRates.yaml', 'ibkr-fx-rates.csv'].map(f => {
    const file = path.join(dataDir, f);
    return [file, fs.existsSync(file) ? fs.readFileSync(file) : null];
  });
  const up = async (f) => {
    await page.goto(`${BASE_URL}/import`);
    await page.setInputFiles('[data-testid="import-file-input"]', path.join(samples, f));
    await page.click('[data-testid="import-upload-button"]');
    await page.waitForLoadState('networkidle');
  };

  try {
    fs.writeFileSync(path.join(dataDir, 'FxRates.yaml'), 'pairs:\n  - USD/CHF\n  - EUR/CHF\n');
    // A later snapshot from an earlier capture would hide the sample's positions.
    fs.readdirSync(dataDir).filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f))
      .forEach(f => fs.unlinkSync(path.join(dataDir, f)));
    await up('OpenPositionsFlexMyFInAppv1_sanitised.csv');
    await page.click('[data-testid="import-confirm-button"]');
    await page.waitForURL(/\/portfolio/);
    await shot(page, dir, '01_portfolio_ibkr_rate_dates.png');

    await up('ibkr_fx_zero_rate.csv');
    await shot(page, dir, '02_import_rate_error.png');
  } finally {
    for (const [file, content] of saved) {
      if (content) fs.writeFileSync(file, content);
      else fs.rmSync(file, { force: true });
    }
  }
}

async function captureFeatureQ(page) {
  const dir = path.join(OUT_DIR, 'Q_imported_at_snapshots');
  ensureDir(dir);
  console.log('\n[Q] Imported-at snapshots');
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  const d = new Date(); d.setDate(d.getDate() - 1);
  const date = [d.getFullYear(), d.getMonth() + 1, d.getDate()].map(n => String(n).padStart(2, '0')).join('-');
  const ibkr = (aapl, vt) => [
    '"Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"',
    `"Open Positions","Data","AAPL","Apple Inc","STK","USD","${aapl}","1400","150","1500","100","${date}"`,
    `"Open Positions","Data","VT","World ETF","ETF","USD","${vt}","2500","100","2000","-500","${date}"`,
  ].join('\n');
  const accounts = (a, b) => [
    'bankName,accountNumber,accountType,balance,currency,asOfDate',
    `Chase,000111222,CHECKING,${a},USD,2026-08-31`,
    `Wells Fargo,333444555,SAVINGS,${b},USD,2026-08-31`,
  ].join('\n');
  const importPortfolio = async (csv) => {
    await page.goto(`${BASE_URL}/import`);
    await page.setInputFiles('[data-testid="import-file-input"]',
      { name: 'ibkr.csv', mimeType: 'text/csv', buffer: Buffer.from(csv) });
    await page.click('[data-testid="import-upload-button"]');
    await page.click('[data-testid="import-confirm-button"]');
    await page.waitForURL(/\/portfolio/);
  };
  const optionValues = (sel) => page.locator(`${sel} option`)
    .evaluateAll(os => os.map(o => o.value));

  fs.readdirSync(dataDir).filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f))
    .forEach(f => fs.unlinkSync(path.join(dataDir, f)));
  await importPortfolio(ibkr('10', '20'));
  await page.waitForTimeout(100);
  await importPortfolio(ibkr('30', '40'));
  await page.goto(`${BASE_URL}/portfolio`);
  await shot(page, dir, '01_portfolio_import_selector_open.png');
  const pv = await optionValues('[data-testid="portfolio-import-select"]');
  await page.goto(`${BASE_URL}/portfolio?importId=${encodeURIComponent(pv[1])}`);
  await shot(page, dir, '02_portfolio_earlier_import.png');

  await importCsv(page, accounts('100.00', '200.00'));
  await page.waitForTimeout(100);
  await importCsv(page, accounts('111.00', '222.00'));
  await page.goto(`${BASE_URL}/accounts`);
  await shot(page, dir, '03_accounts_import_selector.png');
  const av = await optionValues('[data-testid="snapshot-date-select"]');
  await page.goto(`${BASE_URL}/accounts?importId=${encodeURIComponent(av[1])}&bankName=Chase&sortField=balance&sortDir=desc`);
  await shot(page, dir, '04_accounts_earlier_import_filtered.png');
}

async function captureFeatureR(page) {
  const dir = path.join(OUT_DIR, 'R_platform_neutral_holdings');
  ensureDir(dir);
  console.log('\n[R] Platform-neutral holdings');
  const root = path.join(fileURLToPath(import.meta.url), '..', '..', '..', 'e2e');
  const dataDir = path.join(os.homedir(), '.finance-app', 'data');
  const clear = () => fs.readdirSync(dataDir).filter(f => /^ibkr-(positions|trades)-.*\.csv$/.test(f))
    .forEach(f => fs.unlinkSync(path.join(dataDir, f)));

  clear();
  await page.goto(`${BASE_URL}/import`);
  await page.setInputFiles('[data-testid="import-file-input"]',
    path.join(root, 'sample_data', 'OpenPositionsFlexMyFInAppv1_sanitised.csv'));
  await page.click('[data-testid="import-upload-button"]');
  await page.click('[data-testid="import-confirm-button"]');
  await page.waitForURL(/\/portfolio/);
  await shot(page, dir, '01_portfolio_after_flex_import.png');

  // A pre-existing bare-date import, selected in the import selector.
  const stored = fs.readdirSync(dataDir).find(f => /^ibkr-positions-.*\.csv$/.test(f));
  fs.copyFileSync(path.join(dataDir, stored), path.join(dataDir, 'ibkr-positions-2026-12-30.csv'));
  await page.goto(`${BASE_URL}/portfolio?importId=2026-12-30`);
  await shot(page, dir, '02_portfolio_bare_date_import_selected.png');
  clear();
}

// ── Main ─────────────────────────────────────────────────────────────────────

const browser = await chromium.launch({ headless: true });
const page = await browser.newPage();
await page.setViewportSize({ width: 1280, height: 900 });

console.log('Logging in…');
await login(page);

console.log('Importing fixture data…');
await importCsv(page, FIXTURE_CSV);

await captureDashboard(page);
await capturePortfolio(page);
await captureColumnSorting(page);
await captureFilterBar(page);
await captureFilteredTotal(page);
await captureAsOfDate(page);
await captureFeatureE(page);
await captureTotalRowStyling(page);
await captureFeatureH(page);
await captureFeatureI(page);
await captureAccountImport(page);
await captureFeatureK(page);
await captureFeatureL(page);
await captureFeatureM(page);
await captureFeatureN(page);
await captureFeatureO(page);
await captureFeatureP(page);
await captureFeatureQ(page);
await captureFeatureR(page);

await browser.close();
console.log(`\nDone. Screenshots saved to: ${OUT_DIR}`);
