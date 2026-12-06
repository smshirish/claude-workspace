# Design

**Issue:** #22

## Overview

Add `ACCOUNTS` as a third `ImportDataType` and plug two format plugins plus one import target into the existing #20 framework (`ImportPluginRegistry`, `ImportApplicationService`, `ImportController`, `PendingImport`). Preview stays side-effect free: plugins map rows to `BankAccount`s with **real** account numbers. Anonymisation happens only in the Accounts import target on confirm: load mapping → assign ANON ids → write mapping → write snapshot, with compensation if the snapshot write fails. `JsonFileAccountIdResolver` reloads the mapping file when it changes, so the Accounts page shows new real numbers without a restart. The Accounts-page upload form and `POST /accounts/import` are removed.

## Components

All paths under `src/main/java/com/finance/app/` unless stated.

### Domain

| Component | Change | Notes |
|---|---|---|
| `domain/model/importing/ImportDataType` | add `ACCOUNTS("Accounts", ["Bank Name","Account Number","Account Type","Balance","Currency","As Of Date"])` | Column names are the preview columns and the `ImportError.column` values. |
| `domain/model/importing/AccountImport` | **new** record `(LocalDate asOfDate, List<BankAccount> accounts, boolean anonymise)` | Domain payload carried in `PendingImport`. `accounts` hold real numbers (raw sheet) or numbers as given (Finance App). `anonymise` is true only for the raw sheet. |
| `domain/service/AccountNumberAnonymiser` | **new**, pure, no I/O | `Result assign(Map<String,String> anonToReal, List<String> realNumbers)`. Same rules as `tools/csv-converter` `Anonymiser`: every existing key must match `ANON-\d{4,}` else `AccountImportException("Invalid anonymisation ID in existing mapping: '<key>'")`; next id = max(existing suffix)+1 (start `ANON-0001`), formatted `ANON-%04d`; known real number keeps its id; duplicates in the file share one id; existing entries are never removed. `Result(Map<String,String> anonToReal, Map<String,String> realToAnon, boolean changed)`; `changed` is false when no new entry was added. |
| `domain/port/out/AnonymisationMappingRepository` | **new** port | `Map<String,String> load()` — missing file → empty map; blank path → `AccountImportException("Anonymisation mapping file path is not configured (finance.anonymisation.mapping-file)")`; unreadable / not a JSON string→string object → `AccountImportException("Cannot read anonymisation mapping file <path>: <reason>")`. `void save(Map<String,String> anonToReal)` — throws `AccountImportException` on failure. |

`AccountImportException` (existing) is the single exception type for confirm-time account failures.

### Infrastructure — importing (`infrastructure/adapter/out/importing/`)

| Component | Change | Notes |
|---|---|---|
| `BankAccountsSheetPlugin` | **new**, `ImportFormatPlugin<AccountImport>`, `formatName()` = `"Bank accounts sheet"`, constructor `(Clock clock)` | See "Raw sheet parsing". Reuses `CsvImportSupport.readLines` / `firstNonBlank` / `index` / `isNumber`. |
| `FinanceAppAccountsCsvPlugin` | **new**, `ImportFormatPlugin<AccountImport>`, `formatName()` = `"Finance App accounts CSV"`, constructor `(Clock clock)` | See "Finance App CSV parsing". Delegates row rules to `AccountCsvRowValidator(clock)` and header check to `AccountCsvSchemaValidator`. |
| `AccountsImportTarget` | **new**, `ImportTarget<AccountImport>`, `dataType()` = `ACCOUNTS`, constructor `(SnapshotAwareAccountRepository, AnonymisationMappingRepository)` | See "Confirm". |
| `CsvImportSupport` | Javadoc only ("shared CSV reading for import plugins"); no behaviour change | Package-private helpers are reused as-is. |

### Infrastructure — persistence (`infrastructure/adapter/out/persistence/`)

| Component | Change | Notes |
|---|---|---|
| `JsonFileAnonymisationMappingRepository` | **new**, implements `AnonymisationMappingRepository`, constructor `(String path)` | Jackson `Map<String,String>`. `save` writes pretty-printed JSON sorted by key (`TreeMap`) to `<file>.tmp` in the same directory, then `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`; creates parent directories; deletes the temp file on failure. |
| `JsonFileAccountIdResolver` | change: reload on file change | Keeps current lenient behaviour (missing/unreadable → numbers shown as-is, warning logged). Caches the map together with the file's `lastModified` and `size`; `resolve` re-reads the file when either differs from the cached values (or the file appears/disappears). Constructor signature unchanged. |

### Infrastructure — web / config / templates

| Component | Change |
|---|---|
| `infrastructure/config/ImportBeanConfig` | Register `new BankAccountsSheetPlugin(clock)` and `new FinanceAppAccountsCsvPlugin(clock)` in the registry (inject the existing `Clock` bean). New beans `AnonymisationMappingRepository` (`@Value("${finance.anonymisation.mapping-file:}")`) and `AccountsImportTarget`; add the target to the `ImportApplicationService` targets list. |
| `infrastructure/config/AccountBeanConfig` | `accountIdResolver` uses `${finance.anonymisation.mapping-file:}` (empty default) so a missing property does not stop startup; the raw-sheet confirm reports it instead (req 11). |
| `infrastructure/adapter/in/web/ImportController` | `confirm`: (a) for `ACCOUNTS`, redirect to `/accounts?asOfDate=<asOfDate>&importSuccess=true&importCount=<rowCount>` (reuses the existing Accounts success banner); Portfolio/Trades keep `redirect:/portfolio`. (b) catch `AccountImportException`: keep the pending import in the session, re-render `import` with `dataTypes`, `preview` and `confirmError` = exception message. |
| `infrastructure/adapter/in/web/AccountController` | Remove `POST /accounts/import`, `populateErrorModel`, and the `ImportAccountsUseCase` constructor dependency. `GET /accounts` unchanged. |
| `templates/import.html` | Add `<div th:if="${confirmError}" class="error-box" data-testid="import-confirm-error">` inside the preview section, above the Confirm form. No other change (no data-type preselect, see below). |
| `templates/accounts.html` | Remove the upload form (`accounts-import-form`) and the now-unused `importError`, `schemaError`, `rowErrors` banners. Add `<a th:href="@{/import}" data-testid="accounts-import-link">Import</a>` near the page title. Empty-state text: "No accounts imported yet." followed by `<a th:href="@{/import}" data-testid="accounts-empty-import-link">Import accounts</a>`. |

Not changed: `ImportFormatPlugin`, `ImportTarget`, `ImportPluginRegistry`, `ImportApplicationService`, `PendingImport`, `ParseResult`, `ImportPreview`, `CsvFileAccountRepository`, `AccountCsvRowValidator`, `AccountCsvSchemaValidator`.

Left in place (dead after this change, cleanup later — see handoff): `ImportAccountsUseCase`, `ImportResult`, `AccountFileParser`, `OpenCsvAccountParser`, the `importAccountsUseCase` bean.

## Data flow / behaviour

### Detection (req 3, 4)

`ImportController.preview` already strips the BOM. The registry only asks plugins of the selected data type, so Portfolio/Trades files uploaded as Accounts (and vice versa) are unrecognised; the existing `UnrecognisedFormatException` message lists `registry.formatNames(ACCOUNTS)` = "Bank accounts sheet", "Finance App accounts CSV".

- **Bank accounts sheet** `detects`: first non-blank record (`CsvImportSupport.firstNonBlank`), cells trimmed, contains all of `bank`, `acc_no`, `amount_chf`, `account_currency`, `as_of_date` (order free, extra and trailing empty cells ignored).
- **Finance App accounts CSV** `detects`: first record passes `AccountCsvSchemaValidator` (first six cells equal `bankName,accountNumber,accountType,balance,currency,asOfDate` in order; extra trailing columns allowed — the existing schema rule, req 14). Wrong order, typo or missing column → not detected → unrecognised-format error.

The two header sets are disjoint, so at most one Accounts plugin matches.

### Raw sheet parsing (req 5–8, 16, 17)

Row numbers in `ImportRow` / `ImportError` are 1-based file line numbers (header = 1), as in the other plugins.

1. Header index via `CsvImportSupport.index`. `accountType` column is optional.
2. Data records: skip any record whose first cell is blank after trim (summary rows and blank lines).
3. No account rows left → single error `ImportError(1, "File", "No accounts found")`.
4. Per account row, build values in `ImportDataType.ACCOUNTS.columns()` order:
   - `Bank Name` ← `bank`, `Account Number` ← `acc_no`, `Currency` ← `account_currency`: required (`"Value is required"`).
   - `Balance` ← `amount_chf`: required; `CsvImportSupport.isNumber` else `"Not a number: '<v>'"`.
   - `Account Type` ← `accountType`: blank or column missing → `SAVINGS`; otherwise must be an `AccountType` name (exact, upper-case) else `"'<v>' is not a valid account type. Allowed values: SAVINGS, CHECKING, CREDIT, INVESTMENT"`.
   - `As Of Date` ← `as_of_date`: required; parsed with `DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yy")` in `Locale.ENGLISH` (two-digit year → 20yy), shown in ISO form; parse failure → `"Invalid date '<v>', expected dd-MMM-yy (e.g. 10-Oct-26)"`; after `LocalDate.now(clock)` → `"Date must not be in the future"`.
5. Single date (req 8): the first successfully parsed date is the import's as-of date; every row whose parsed date differs gets `ImportError(line, "As Of Date", "More than one as-of date in file: expected <first>, found <d>")`.
6. `ParseResult(asOfDate, rows, errors)`.
7. `map`: `AccountImport(asOfDate, rows → BankAccount.create(bank, accNo, type, balance, currency, asOfDate), anonymise = true)`.

### Finance App CSV parsing (req 14, 16)

1. Data records after the header (blank lines skipped) are passed to `AccountCsvRowValidator.validate`. Each `RowValidationError(rowNumber, column, message)` becomes `ImportError(lineNumber, domainColumn, message)` where `lineNumber` is the record's file line and `domainColumn` maps `bankName→Bank Name, accountNumber→Account Number, accountType→Account Type, balance→Balance, currency→Currency, asOfDate→As Of Date`.
2. No data rows → `ImportError(1, "File", "No accounts found")`.
3. Same single-date rule as the raw sheet (step 5 above), applied to rows whose date parsed.
4. Preview rows show the six values as given (date already ISO).
5. `map`: `AccountImport(asOfDate, accounts, anonymise = false)`.

### Preview (req 10, 15, 17)

Unchanged #20 flow: `ImportApplicationService.preview` → `ImportPreview` + payload (`null` when errors). No mapping-file access during preview; preview rows show real / as-given numbers.

### Confirm (req 9–12, 18, 19)

`ImportController.confirm` → `ImportApplicationService.confirm` → `AccountsImportTarget.save(AccountImport p)`:

```
if !p.anonymise:
    snapshotRepo.saveSnapshot(p.accounts, p.asOfDate); return
before = mappingRepo.load()                       // throws: not configured / unreadable → nothing written
r = anonymiser.assign(before, realNumbers(p))     // throws: invalid key → nothing written
anonAccounts = p.accounts.map(a -> a.withResolvedAccountNumber(r.realToAnon[a.accountNumber]))
if r.changed: mappingRepo.save(r.anonToReal)      // atomic temp+move; throws → nothing written
try:
    snapshotRepo.saveSnapshot(anonAccounts, p.asOfDate)   // replaces same-date snapshot
catch RuntimeException e:
    if r.changed: mappingRepo.save(before)        // compensate
    throw AccountImportException("Could not save account snapshot: " + e.getMessage(), e)
```

- Mapping first, snapshot second: a snapshot never references an ANON id missing from the mapping. Compensation restores the previous entries (req 10). If the mapping file did not exist before, compensation writes `{}` (no entries).
- Re-import of the same file: `changed` is false, mapping file is not rewritten (byte-identical, req 19); snapshot is replaced.
- On success the controller redirects to `/accounts?asOfDate=…&importSuccess=true&importCount=…`; `AccountController` resolves ids through `JsonFileAccountIdResolver`, which sees the new file `lastModified`/`size` and reloads (req 12).
- On `AccountImportException` the Import page shows the preview plus `import-confirm-error`; the pending import stays in the session so the user can retry after fixing the mapping file.

### Accounts page (req 20, 21)

Import page has no query-parameter preselect mechanism today (`ImportController.show` only reads the session), so per req 20 the Import page is not changed for preselection; the links go to plain `/import`. `POST /accounts/import` has no other caller in `src/main` (only `accounts.html`), so it is removed. Sorting, filtering, totals and snapshot selector code is untouched.

## Test approach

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

## Risks / open questions

- Existing `capture.mjs` functions `csv_import` / `csv_validation` drive the removed upload form; e2e rules forbid editing existing capture functions (handoff open item).
- Compensation when the mapping file did not exist writes `{}` rather than deleting it (no entries, functionally equal to "missing").
- `JsonFileAccountIdResolver` change detection relies on `lastModified` + `size`; a same-size rewrite within the file system's timestamp granularity is missed. Import writes only add entries (size grows), so import-driven changes are always seen.
- Snapshot write in `CsvFileAccountRepository` is not itself atomic (pre-existing).

## Related ADRs

- None. Candidate for design review: "In-app anonymisation on confirm — mapping written before snapshot, with compensation; resolver reloads on change."

## Agentic instructions

Guidelines for how agents should use the documents in this work item.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Read for original intent. Do not modify. |
| `requirements.md` | Single source of truth for what to build. |
| `requirements-review.md` | Historical record only. Do not read unless linked from handoff. |
| `design.md` | Single source of truth for how to build. |
| `design-review.md` | Historical record only. Do not read unless linked from handoff. |
| `pipeline/work-items/<id>/handoff.md` | Status and open items. Update after each stage. |
| `pipeline/work-items/<id>/cost.md` | Record approximate token usage for the stage. |
| `docs/adr/` | Read related ADRs before deciding. |

### Stage rules

- Agents must not edit live documents after they are approved, unless the human explicitly reopens them.
- Agent artifacts in `pipeline/work-items/<id>/` (`handoff.md`, `cost.md`, `result.json`, etc.) may be written freely.
- If an agent needs a clarification that changes requirements or design, stop and record the question in `handoff.md`.
- Do not duplicate content between a live document and its review record.

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not push or merge branches.
