# Test Plan: 022 - Account Import (raw bank accounts sheet + Finance App accounts CSV)

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

Fixture rule: unit tests build small CSV strings inline; the full sample `e2e/sample_data/sanitised_sample_accounts_raw.csv` is used only by the raw-sheet happy-path tests (copy to `src/test/resources/importing/accounts_raw_sample.csv` for unit/integration tests). Use a fixed `Clock` (e.g. 2026-12-06).

### Unit

**`AccountNumberAnonymiserTest`**
- Empty mapping, 3 numbers → `ANON-0001..0003` in file order, `changed` true.
- Existing `{ANON-0001: A, ANON-0007: B}` + numbers `[B, C]` → B keeps `ANON-0007`, C gets `ANON-0008`, A kept.
- Same number twice in input → one id.
- All numbers known → identical map, `changed` false.
- Key `FOO-1` or `ANON-x` → `AccountImportException` naming the key.

**`BankAccountsSheetPluginTest`**
- `detects`: sample header (with trailing empty column) → true; header in different column order → true; Finance App header, Portfolio Flex header, Trades Flex header → false.
- Sample file: 19 rows, as-of 2026-10-10, no errors, line numbers 2..20, summary lines 21–28 absent, `Account Number` of row 2 = `1037 201 1`, `Balance` = `42545`, `Currency` = `CHF`, `Account Type` = `SAVINGS`.
- `accountType` column present: blank → `SAVINGS`; `CHECKING` → `CHECKING`; `MORTGAGE` → error on that line, column `Account Type`.
- Bad `amount_chf` (`12a`) → `Balance` "Not a number" error with line number.
- Bad date (`2026-10-10`, `32-Oct-26`) → `As Of Date` error; lower-case `10-oct-26` accepted.
- Two distinct dates → error on the differing row(s), column `As Of Date`.
- Future date (clock 2026-12-06, date `07-Dec-26`) → "Date must not be in the future".
- Missing required value (blank `bank`, blank `acc_no` with non-blank first column) → "Value is required".
- Header only, and header + summary rows only → single error `File: No accounts found`.
- All errors reported at once (file with 3 different problems → 3 errors).
- `map` → `AccountImport` with 19 accounts, real numbers, `anonymise` true, as-of date set on each account.

**`FinanceAppAccountsCsvPluginTest`**
- `detects`: exact header → true; header + extra trailing column → true; wrong order, typo (`acctNumber`), missing column, raw-sheet header → false.
- Valid 3-row file → 3 rows, as-of date from file, values as given, no errors.
- Validator errors are mapped to file line numbers (data row 1 → line 2) and domain column names (`balance` → `Balance`): bad balance, bad account type, blank bank name, bad date, future date; multi-error file reports all.
- Two distinct dates → `As Of Date` error.
- Header only → `File: No accounts found`.
- `map` → `anonymise` false, numbers unchanged.

**`AccountsImportTargetTest`** (mocks for both ports)
- Raw import, empty mapping → `mappingRepo.save` with 19 entries, then `saveSnapshot` with only `ANON-NNNN` numbers (verify order with `InOrder`).
- Raw import, all numbers known → no `mappingRepo.save`; snapshot saved with the known ids.
- Raw import, one new number → saved mapping keeps old entries and adds max+1.
- `mappingRepo.load` throws → exception propagates, no `save`, no `saveSnapshot`.
- Invalid key in loaded mapping → exception, no writes.
- `mappingRepo.save` throws → no `saveSnapshot`.
- `saveSnapshot` throws → `mappingRepo.save(before)` called, `AccountImportException` thrown.
- Finance App import (`anonymise` false) → `saveSnapshot` with numbers as given, mapping port never touched.

**`JsonFileAnonymisationMappingRepositoryTest`** (`@TempDir`)
- Missing file → empty map. Blank path → "not configured" exception.
- Malformed JSON, JSON array, non-string values → `AccountImportException`.
- `save` creates parent directories; round trip equals input; output sorted by key; no `.tmp` left behind.

**`JsonFileAccountIdResolverTest`** (new case; existing cases unchanged)
- Resolver created with mapping `{ANON-0001: X}`; file rewritten with an added `ANON-0002: Y` (bump `lastModified`) → `resolve("ANON-0002")` returns `Y` without a new instance.
- File created after construction → picked up.

**`ImportApplicationServiceTest`** (add case)
- `ACCOUNTS` pending import is routed to the target whose `dataType()` is `ACCOUNTS`.

### Integration / MockMvc

**`ImportControllerTest`** (MockMvc, mocked use cases)
- `GET /import` model `dataTypes` contains `ACCOUNTS`.
- `POST /import/preview` with `dataType=ACCOUNTS` and `UnrecognisedFormatException` → `formatError` rendered.
- `POST /import/confirm` with an `ACCOUNTS` pending import (as-of 2026-10-10, 19 rows) → `302` to `/accounts?asOfDate=2026-10-10&importSuccess=true&importCount=19`; pending removed.
- Portfolio and Trades confirm still redirect to `/portfolio`.
- Confirm use case throws `AccountImportException("boom")` → view `import`, model `confirmError` = "boom", `preview` present, session still holds the pending import.

**`AccountControllerTest`** (MockMvc)
- `GET /accounts` HTML has `data-testid="accounts-import-link"` and no `accounts-import-form`.
- Empty state contains `accounts-empty-import-link`.
- `POST /accounts/import` → not 2xx/3xx (endpoint gone).
- Existing sort/filter/total/snapshot-selector tests that do not use the upload endpoint stay unchanged; tests of the removed endpoint are deleted.

**`AccountImportIntegrationTest`** (`@SpringBootTest` + MockMvc, `finance.storage.accounts-file` and `finance.anonymisation.mapping-file` overridden to `@TempDir` paths)
- Preview raw sample as `ACCOUNTS` → format "Bank accounts sheet", 19 rows, no errors; mapping file does not exist afterwards.
- Confirm → `accounts_2026-10-10.csv` has 19 rows, every `accountNumber` matches `ANON-\d{4}`; mapping file has 19 entries; `GET /accounts?asOfDate=2026-10-10` shows `1037 201 1`.
- Second preview+confirm of the same file → mapping file bytes unchanged, still 19 rows.
- Mapping file pre-filled with invalid JSON → confirm shows `import-confirm-error`, no snapshot file, mapping file bytes unchanged.
- Portfolio file previewed as `ACCOUNTS` → error lists "Bank accounts sheet" and "Finance App accounts CSV".

### E2E (Node Playwright, `e2e/tests/account-import.spec.ts`)

**Setup.** Start the backend with the mapping file at a temporary path, never `local/`: `MAPPING_FILE=/tmp/finance-e2e/anonym_to_real_id.json bin/start.sh` (OS environment variables take precedence over `app.env`, which is imported as config data). Run tests with the same `MAPPING_FILE` exported so specs can read/reset it; `beforeEach` of the anonymisation tests deletes the file. Add a helper `importAccounts(page, filePath)` in `e2e/tests/helpers/` (Import page → select Accounts → upload → Confirm).

**Fixtures** (small files under `e2e/data/`, except the happy path which uses `e2e/sample_data/sanitised_sample_accounts_raw.csv`):
`accounts_raw_small.csv` (3 accounts + 1 summary row, BOM, trailing empty column), `accounts_raw_small_plus_one.csv` (same 3 + 1 new number), `accounts_raw_blank_type.csv` (has `accountType` column, one blank, one `CHECKING`), `accounts_raw_invalid_bad_number.csv`, `accounts_raw_invalid_bad_date.csv`, `accounts_raw_invalid_two_dates.csv`, `accounts_raw_invalid_account_type.csv`, `accounts_raw_summary_only.csv`, `accounts_raw_future_date.csv` (date `31-Dec-99`), `accounts_financeapp_valid.csv` (as-of 2026-09-30).

**Scenarios**
1. Sample raw file as Accounts → format "Bank accounts sheet", as-of 2026-10-10, 19 rows, no `import-error-list`, Confirm enabled; preview table shows `1037 201 1`; mapping file absent after preview.
2. Confirm → Accounts page for 2026-10-10, `import-success-banner`, 19 `account-row-*`, real numbers shown; mapping file has 19 `ANON-NNNN` keys; snapshot file holds only ANON ids (read from the data dir).
3. Re-import the sample → still 19 rows; mapping file content unchanged.
4. `accounts_raw_small.csv` then `accounts_raw_small_plus_one.csv` → existing 3 ids kept, new number gets `ANON-0004`.
5. Finance App file → format "Finance App accounts CSV", as-of 2026-09-30; after confirm the Accounts page shows the numbers as given; mapping file not created.
6. Each invalid fixture → `import-error-list` with `import-error-<line>-<column>` items, problem rows have `import-row--error`, Confirm disabled; summary-only → "No accounts found".
7. Blank-type fixture → preview `Account Type` `SAVINGS` / `CHECKING`; sample (no column) → `SAVINGS`.
8. Mapping file containing `{"BAD": "x"}` → Confirm shows `import-confirm-error`; no new snapshot date in the Accounts selector; mapping file unchanged. Then delete the mapping file and confirm again → succeeds and the file is created.
9. Portfolio fixture `portfolio_ibkr_valid_2026-11-30.csv` and `trades_flex_valid_small.csv` uploaded as Accounts → `import-format-error` listing both Accounts formats.
10. Accounts page: no `accounts-import-form`; `accounts-import-link` navigates to `/import`; sort, filter, total and snapshot selector still work on imported data.
11. Existing `import.spec.ts` and `trade-import.spec.ts` pass unchanged.

**Existing specs to migrate** (they upload via the removed Accounts form): `accounts.spec.ts`, `csv-validation.spec.ts`, `account-versioning.spec.ts`, `account-asofdate.spec.ts`, `account-filter.spec.ts`, `account-sort.spec.ts`, `account-total.spec.ts` — switch their setup to the Import-page helper. In `csv-validation.spec.ts`, schema-error cases (missing column, wrong order, typo) now expect the unrecognised-format error; row-error cases expect `import-error-*` items on the Import page.

**Screenshots** (`tools/screenshots/capture.mjs`, new `captureAccountImport`, dir `J_account_import`):
1. `01_preview_raw_sheet` — sample raw file preview (format, as-of date, 19 rows, Confirm enabled).
2. `02_preview_errors` — invalid fixture preview with highlighted rows and error list, Confirm disabled.
3. `03_unrecognised_format` — Portfolio file uploaded as Accounts.
4. `04_accounts_after_import` — Accounts page after confirm with success banner and real numbers.
5. `05_accounts_import_link` — Accounts page header showing the Import link (no upload form).
6. `06_confirm_error` — invalid mapping file confirm error.
