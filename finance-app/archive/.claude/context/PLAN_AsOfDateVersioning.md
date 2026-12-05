# Implementation Plan: AsOfDateVersioning

---

## 1. Feature Requirements

### FR-1: Snapshot-keyed import — single date per CSV, replace-on-reimport

The import pipeline stores each CSV as an immutable, versioned snapshot keyed by its `asOfDate`.

- Precondition: CSV passes existing two-tier validation (Feature D); every row already carries a valid, non-future `asOfDate`.
- **New business rule (post-parse check):** All rows in a single CSV must share the same `asOfDate`. If any row's `asOfDate` differs from row 1's `asOfDate`, the import is rejected with `AccountImportException("All rows must share the same asOfDate")`.
- On success: `repository.saveSnapshot(accounts, asOfDate)` replaces any existing snapshot for that date; all other snapshots are unaffected.
- Empty-file rejection is preserved (existing `AccountImportException`).
- `importAccounts()` returns a new `ImportResult(int accountCount, LocalDate asOfDate)` record so the controller can render the confirmation message.
- After a successful import the controller redirects to `/accounts?asOfDate=<date>&importSuccess=true&importCount=<N>`. The accounts screen renders `"Imported N accounts for YYYY-MM-DD"` from those URL params.

### FR-2: Snapshot listing and selection on the accounts screen

The accounts screen is snapshot-aware.

- `GET /accounts` loads all stored snapshot dates from the repository (descending order).
- **No snapshots exist:** render the existing empty state; no dropdown rendered.
- **At least one snapshot exists:** render `<select data-testid="snapshot-date-select">` pre-selected on the most recent date (or the `?asOfDate=` URL param if supplied and valid). The dropdown lists all dates descending as `YYYY-MM-DD` text.
- Switching the dropdown submits a GET to `/accounts?asOfDate=<selected>` (preserving `sortField` and `sortDir` via hidden inputs; filter params are cleared on snapshot switch by design).
- If `?asOfDate` references a non-existent snapshot date, default silently to the latest.
- All displayed data — accounts table, active filter, sort, filtered balance total — applies to the selected snapshot only.

### FR-3: Snapshot selection persistence via URL parameter

The selected snapshot is encoded in the URL.

- `?asOfDate=YYYY-MM-DD` is the persistence mechanism; no server-side session is required.
- Sort links and the "Clear filter" link preserve the active `asOfDate` param.
- The import success redirect `?asOfDate=<imported-date>` pre-selects the just-imported snapshot.

### FR-4: Per-date file storage in the repository

The persistence layer stores each snapshot as a separate CSV file.

- Storage path: `<dataDir>/accounts_<YYYY-MM-DD>.csv` (e.g. `~/.finance-app/data/accounts_2026-09-30.csv`).
- `saveSnapshot(accounts, date)` writes (or overwrites) the per-date file.
- `findByAsOfDate(date)` reads that file; returns empty list if the file does not exist.
- `findAllAsOfDates()` scans the data directory for files matching `accounts_*.csv`, parses the date suffix, and returns them sorted descending.
- The existing `accounts.csv` single-file path, `saveAll()`, `findAll()`, and `deleteAll()` are preserved unchanged for backward compatibility with existing tests.

---

## 2. Acceptance Criteria

| ID | Criterion |
|---|---|
| AC-1 | A valid import CSV (all rows share `asOfDate=2026-08-31`) produces `ImportResult(3, 2026-08-31)`; the redirect lands on `/accounts?asOfDate=2026-08-31&importSuccess=true&importCount=3`; the page shows `"Imported 3 accounts for 2026-08-31"` |
| AC-2 | An import CSV where row 2 has a different `asOfDate` than row 1 is rejected with `AccountImportException`; `accounts-import-error-banner` is shown; no snapshot is written |
| AC-3 | Importing a CSV with `asOfDate=2026-09-30` after an existing `2026-08-31` snapshot exists: the `2026-09-30` snapshot is created; the `2026-08-31` snapshot is unaffected |
| AC-4 | Re-importing a CSV with `asOfDate=2026-08-31` (already stored) replaces that snapshot; the total row count changes to reflect the new import; other snapshots are unaffected |
| AC-5 | First visit to `/accounts` with no snapshots: `snapshot-date-select` absent; existing empty state shown |
| AC-6 | `/accounts` with one or more snapshots: `snapshot-date-select` visible; latest date pre-selected; accounts shown for that date |
| AC-7 | `/accounts?asOfDate=2026-08-31` with two snapshots: `2026-08-31` pre-selected in dropdown; accounts reflect the `2026-08-31` snapshot |
| AC-8 | `/accounts?asOfDate=9999-99-99` (non-existent date): defaults to latest snapshot; no error |
| AC-9 | Switching the dropdown navigates to the selected snapshot; the accounts table, filtered total, and filter form all reflect the new snapshot; previously active filters are cleared |
| AC-10 | Sort links and "Clear filter" link in the accounts view preserve the active `?asOfDate` parameter |

---

## 3. Component Breakdown

### 3.1 New Domain Exceptions
None. `AccountImportException` (existing, `domain/exception/`) covers the mixed-date rejection (AC-2).

### 3.2 New Domain Value Objects / Records

**`ImportResult`** (NEW — `domain/port/in/ImportAccountsUseCase` — nested record)
```java
record ImportResult(int accountCount, LocalDate asOfDate) {}
```
Returned by `importAccounts()` so the controller can build the confirmation redirect URL without reaching into the account list.

### 3.3 New / Modified Domain Services

**`AccountApplicationService`** (MODIFIED — `application/service/`)

Now also implements new `GetSnapshotDatesUseCase`.

`importAccounts(command)` — new flow:
1. `accounts = parser.parse(...)` (existing)
2. If empty → throw `AccountImportException` (existing)
3. **New:** extract `asOfDate = accounts.get(0).asOfDate()`; if any account's `asOfDate()` differs, throw `AccountImportException("All rows must share the same asOfDate")`
4. `repository.saveSnapshot(accounts, asOfDate)` ← replaces `deleteAll()` + `saveAll()`
5. Return `new ImportResult(accounts.size(), asOfDate)`

`getAllAccounts(AccountSortCriteria criteria, LocalDate asOfDate)` — **new overload:**
- `repository.findByAsOfDate(asOfDate)` → apply sort comparator → return

`getAllAccounts(AccountSortCriteria criteria)` — **unchanged** (delegates to `repository.findAll()`, kept for backward compat of existing tests)

`filterAccounts(AccountFilterCriteria criteria, LocalDate asOfDate)` — **new overload:**
- `repository.findByAsOfDate(asOfDate)` → apply filter predicates → return

`filterAccounts(AccountFilterCriteria criteria)` — **unchanged** (delegates to `repository.findAll()`, kept for backward compat of existing tests)

`getSnapshotDates()` — **new method** (implements `GetSnapshotDatesUseCase`):
- Returns `repository.findAllAsOfDates()`

### 3.4 Modified Infrastructure Adapters (Out-bound / Persistence)

**`CsvFileAccountRepository`** (MODIFIED — `infrastructure/adapter/out/persistence/`)

New methods:

`saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate)`:
- Derives filename: `"accounts_" + asOfDate + ".csv"` in the existing data directory
- Writes header + formatted lines using existing `HEADER` and `formatLine()` logic
- Overwrites any existing file for that date (replace-on-reimport)

`findByAsOfDate(LocalDate asOfDate)`:
- Derives filename; if file absent returns `Collections.emptyList()`
- Reads and parses using existing `parseLine()` logic (identical to `findAll()`)

`findAllAsOfDates()`:
- Uses `Files.list(dataDir)` to find files matching `"accounts_*.csv"`
- For each match: extracts suffix via `filename.substring("accounts_".length(), filename.length() - ".csv".length())`; parses as `LocalDate`; silently skips unparseable names
- Returns `List<LocalDate>` sorted descending

Existing `saveAll()`, `findAll()`, `deleteAll()` are **unchanged** — they continue to operate on `accounts.csv`.

### 3.5 Modified Web Adapters (In-bound / Controllers)

**`AccountController`** (MODIFIED — `infrastructure/adapter/in/web/`)

New constructor dependency: `GetSnapshotDatesUseCase getSnapshotDatesUseCase`

`showAccounts()` — new parameters added:
- `@RequestParam(required = false) String asOfDate` — the snapshot to display
- `@RequestParam(required = false) Boolean importSuccess` — signals post-import confirmation
- `@RequestParam(required = false, defaultValue = "0") int importCount` — for the confirmation message

New flow in `showAccounts()`:
1. Load `List<LocalDate> snapshotDates = getSnapshotDatesUseCase.getSnapshotDates()` (may be empty)
2. Determine `selectedDate`:
   - If `snapshotDates` is empty → `selectedDate = null`
   - Else if `asOfDate` param is non-null → try `LocalDate.parse(asOfDate)`; if parsing fails or date not in `snapshotDates` → `selectedDate = snapshotDates.get(0)` (latest)
   - Else → `selectedDate = snapshotDates.get(0)`
3. Load accounts:
   - If `selectedDate == null` → `accounts = emptyList()` (no snapshots yet)
   - Else if any filter param active → `filterAccountsUseCase.filterAccounts(criteria, selectedDate)`
   - Else → `getAllAccountsUseCase.getAllAccounts(sortCriteria, selectedDate)`
4. Add model attributes: `snapshotDates`, `selectedAsOfDate`, `importSuccess`, `importCount` (existing attrs unchanged)
5. Update `clearFilterUrl` to include `&asOfDate=<selectedDate>` when `selectedDate != null`

`importAccounts()` — new flow:
- On success: `ImportResult result = importAccountsUseCase.importAccounts(cmd)` → `redirect:/accounts?asOfDate=<result.asOfDate()>&importSuccess=true&importCount=<result.accountCount()>`
- On error: load accounts for display using existing `getAllAccountsUseCase.getAllAccounts(DEFAULT)` (unchanged) — error re-render does not require snapshot selection

Model attributes added / changed:

| Attribute | Type | Condition | Purpose |
|---|---|---|---|
| `snapshotDates` | `List<LocalDate>` | always | Dropdown options; empty → no dropdown |
| `selectedAsOfDate` | `LocalDate` | when snapshots exist | Pre-selected dropdown value; also used in links |
| `importSuccess` | `Boolean` | when `importSuccess` param is `true` | Drives success banner visibility |
| `importCount` | `int` | when `importSuccess` param is `true` | Account count in success message |

**`AccountBeanConfig`** (MODIFIED — `infrastructure/config/`)
- Add `@Bean public GetSnapshotDatesUseCase getSnapshotDatesUseCase()` returning a new `AccountApplicationService` instance (stateless; same pattern as the existing three wrapper beans)

**Domain port in — `ImportAccountsUseCase`** (MODIFIED — `domain/port/in/`):
- Return type of `importAccounts()` changes from `List<BankAccount>` to `ImportResult`
- `ImportResult` added as a nested record

**Domain port in — `GetAllAccountsUseCase`** (MODIFIED — `domain/port/in/`):
- Add overload: `List<BankAccount> getAllAccounts(AccountSortCriteria criteria, LocalDate asOfDate)`
- Keep existing `List<BankAccount> getAllAccounts(AccountSortCriteria criteria)` for backward compat

**Domain port in — `FilterAccountsUseCase`** (MODIFIED — `domain/port/in/`):
- Add overload: `List<BankAccount> filterAccounts(AccountFilterCriteria criteria, LocalDate asOfDate)`
- Keep existing `List<BankAccount> filterAccounts(AccountFilterCriteria criteria)` for backward compat

**Domain port out — `AccountRepository`** (MODIFIED — `domain/port/out/`):
- Add: `void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate)`
- Add: `List<BankAccount> findByAsOfDate(LocalDate asOfDate)`
- Add: `List<LocalDate> findAllAsOfDates()`
- Keep: `saveAll()`, `findAll()`, `deleteAll()` unchanged

**Domain port in — `GetSnapshotDatesUseCase`** (NEW — `domain/port/in/`):
```java
public interface GetSnapshotDatesUseCase {
    List<LocalDate> getSnapshotDates();
}
```

### 3.6 Template / UI Changes

**`accounts.html`** (MODIFIED — `src/main/resources/templates/`)

**Import success banner** (new block, inserted above the import form):
```html
<div th:if="${importSuccess}" data-testid="import-success-banner"
     class="alert alert-success">
    <span th:text="'Imported ' + ${importCount} + ' accounts for ' + ${selectedAsOfDate}"></span>
</div>
```

**Snapshot dropdown** (new block, inserted above the accounts table / filter bar):
```html
<div th:if="${snapshotDates != null and !snapshotDates.isEmpty()}"
     data-testid="snapshot-selector">
    <form id="snapshot-form" method="get" action="/accounts">
        <select data-testid="snapshot-date-select" name="asOfDate"
                onchange="document.getElementById('snapshot-form').submit()">
            <option th:each="date : ${snapshotDates}"
                    th:value="${date}"
                    th:text="${date}"
                    th:selected="${date == selectedAsOfDate}">
            </option>
        </select>
        <input type="hidden" name="sortField" th:value="${activeSortField}"/>
        <input type="hidden" name="sortDir"   th:value="${activeSortDir}"/>
    </form>
</div>
```
(Filter params are intentionally not carried — switching snapshots resets the filter.)

**`clearFilterUrl`** — updated in the controller to include `&asOfDate=<selectedDate>` when a snapshot is active. No template change required (existing `th:href="${clearFilterUrl}"` picks up the new value automatically).

**Sort link `href` attributes** — each sort `<a>` currently builds its URL from `sortField` / `sortDir`. The controller must inject `selectedAsOfDate` into the model so the template can append `&asOfDate=...` to each sort link. Update the existing `th:href` expressions on sort links to append `+ '&asOfDate=' + ${selectedAsOfDate}` when `selectedAsOfDate` is not null.

---

## 4. Test Scenarios

### Unit — `AccountApplicationServiceSnapshotTest`

| # | Input | Expected |
|---|---|---|
| S-1 | 3 accounts all with `asOfDate=2026-08-31`; stub `saveSnapshot` noop | Returns `ImportResult(3, 2026-08-31)`; `repository.saveSnapshot` called once with that date |
| S-2 | 2 accounts: row 1 `asOfDate=2026-08-31`, row 2 `asOfDate=2026-09-30` | `AccountImportException` with message containing "same asOfDate" |
| S-3 | 1 account with `asOfDate=null` (should not occur post-validation, but guard) | `AccountImportException` (null asOfDate treated as mixed-date failure) |
| S-4 | `getAllAccounts(DEFAULT, LocalDate.of(2026,8,31))`; repo returns 2 accounts | Returns those 2 accounts sorted by balance ASC |
| S-5 | `filterAccounts(criteria("Chase","",""), LocalDate.of(2026,8,31))`; repo returns 3 accounts (2 Chase, 1 Ally) | Returns 2 Chase accounts |
| S-6 | `getSnapshotDates()`; repo returns `[2026-09-30, 2026-08-31]` | Returns `[2026-09-30, 2026-08-31]` |

### Unit — `AccountApplicationServiceTest` (existing — changes required)

| # | Change | Reason |
|---|---|---|
| Existing import tests | Update expected return type from `List<BankAccount>` to `ImportResult`; update mock expectations from `deleteAll()`+`saveAll()` to `saveSnapshot()` | `importAccounts()` signature and flow changed |

### Integration — `CsvFileAccountRepositorySnapshotTest`

| # | Input | Expected |
|---|---|---|
| P-1 | `saveSnapshot(2 accounts, 2026-08-31)`; `findByAsOfDate(2026-08-31)` | Returns 2 accounts with correct fields; file `accounts_2026-08-31.csv` exists |
| P-2 | `saveSnapshot(3 accounts, 2026-08-31)` then `saveSnapshot(2 accounts, 2026-08-31)` | `findByAsOfDate(2026-08-31)` returns 2 accounts (replaced) |
| P-3 | `saveSnapshot(accounts-A, 2026-08-31)` then `saveSnapshot(accounts-B, 2026-09-30)` | `findAllAsOfDates()` returns `[2026-09-30, 2026-08-31]` |
| P-4 | `findByAsOfDate(2026-01-01)` with no matching file | Returns empty list; no exception |
| P-5 | `findAllAsOfDates()` with no snapshot files in directory | Returns empty list |
| P-6 | `saveAll(2 accounts)`; `findAll()`; `deleteAll()` | Unchanged behaviour on `accounts.csv`; `findAllAsOfDates()` still returns empty (snapshot files not affected) |

### MockMvc — `AccountControllerSnapshotTest`

| # | Scenario | Expected model attributes |
|---|---|---|
| C-1 | `GET /accounts`; `getSnapshotDates` returns empty | `snapshotDates` empty; `selectedAsOfDate` null; `accounts` empty |
| C-2 | `GET /accounts`; `getSnapshotDates` returns `[2026-09-30, 2026-08-31]`; `getAllAccounts(DEFAULT, 2026-09-30)` returns 2 accounts | `selectedAsOfDate = 2026-09-30`; `accounts` size 2 |
| C-3 | `GET /accounts?asOfDate=2026-08-31`; dates `[2026-09-30, 2026-08-31]` | `selectedAsOfDate = 2026-08-31` |
| C-4 | `GET /accounts?asOfDate=invalid`; dates `[2026-09-30]` | Falls back to `selectedAsOfDate = 2026-09-30`; no error |
| C-5 | `GET /accounts?asOfDate=9999-12-31`; dates `[2026-09-30]` (not in list) | Falls back to `selectedAsOfDate = 2026-09-30` |
| C-6 | `GET /accounts?importSuccess=true&importCount=3&asOfDate=2026-09-30` | `importSuccess = true`; `importCount = 3`; `selectedAsOfDate = 2026-09-30` |
| C-7 | `POST /accounts/import` success; `importAccounts` returns `ImportResult(3, 2026-09-30)` | Redirects to `/accounts?asOfDate=2026-09-30&importSuccess=true&importCount=3` |
| C-8 | `POST /accounts/import`; `importAccounts` throws `AccountImportException` ("All rows must share the same asOfDate") | `importError` present; `accounts` present (empty list); no redirect |

---

## 5. E2E Test Plan

### 5.1 Framework & Configuration

**Framework:** Playwright + TypeScript — existing setup in `e2e/` (no new dependencies).

**Test file:** `e2e/tests/account-versioning.spec.ts` (new file)

**Shared helpers:** `login()` from `./helpers/auth`; `writeTempCsv()` / inline CSV pattern (per existing spec convention)

**New helpers:** None

**No new packages required.**

**Breaking changes in existing tests:** Sort link hrefs and `clearFilterUrl` now include `&asOfDate=...`; `snapshot-date-select` appears after any import; import redirect URL gains `?asOfDate=...&importSuccess=true&importCount=N`. See §5.4.

---

### 5.2 Test Fixtures / Data Inventory

| Constant / Fixture | Valid? | Issues | Purpose |
|---|---|---|---|
| `SNAPSHOT_V1_CSV` | Yes | None | 3 accounts, all `asOfDate=2026-08-31` — first snapshot import |
| `SNAPSHOT_V2_CSV` | Yes | None | 2 accounts, all `asOfDate=2026-09-30` — second snapshot; establishes dropdown |
| `REIMPORT_V1_CSV` | Yes | None | 2 accounts, `asOfDate=2026-08-31` — re-import of V1 date to verify replace semantics |
| `MIXED_DATE_CSV` | No | Row 1 `asOfDate=2026-08-31`, row 2 `asOfDate=2026-09-30` | Verify mixed-date rejection (AC-2) |

---

### 5.3 E2E Test Cases — Snapshot Import

> Maps to FR-1, AC-1, AC-2, AC-4. All tests in `describe('Snapshot import')`.

| ID | Scenario | Fixture / State | Assertions |
|---|---|---|---|
| E2E-1 | Import first snapshot | `SNAPSHOT_V1_CSV` (3 accounts) | `[data-testid="import-success-banner"]` text contains "3 accounts for 2026-08-31"; `[data-testid="accounts-table"]` has 3 rows |
| E2E-2 | Import second snapshot with different date | `SNAPSHOT_V2_CSV` (2 accounts) | Success banner contains "2 accounts for 2026-09-30"; `[data-testid="snapshot-date-select"]` visible; "2026-09-30" pre-selected; table has 2 rows |
| E2E-3 | Re-import existing date replaces snapshot | `REIMPORT_V1_CSV` (2 accounts, date=2026-08-31); V1+V2 already imported | Success banner contains "2 accounts for 2026-08-31"; selecting 2026-08-31 from dropdown shows 2 rows (not 3) |
| E2E-4 | Import CSV with mixed asOfDates | `MIXED_DATE_CSV`; clean state | `[data-testid="accounts-import-error-banner"]` visible; `[data-testid="snapshot-date-select"]` absent |

---

### 5.4 E2E Test Cases — Snapshot Selection

> Maps to FR-2, FR-3, AC-5, AC-6, AC-7, AC-8, AC-9, AC-10. All tests in `describe('Snapshot selection')`.

| ID | Scenario | Fixture / State | Assertions |
|---|---|---|---|
| E2E-5 | First visit with no snapshots | Clean storage | `[data-testid="snapshot-date-select"]` absent; `[data-testid="accounts-empty-state"]` visible |
| E2E-6 | View latest snapshot by default | V1+V2 imported | `[data-testid="snapshot-date-select"]` pre-selected on "2026-09-30"; table shows 2 rows |
| E2E-7 | Select older snapshot from dropdown | V1+V2 imported; select "2026-08-31" | Table shows 3 rows (V1 accounts); `snapshot-date-select` shows "2026-08-31" selected |
| E2E-8 | URL param selects snapshot | Navigate to `/accounts?asOfDate=2026-08-31` with V1+V2 imported | `snapshot-date-select` pre-selected on "2026-08-31"; table shows 3 rows |
| E2E-9 | Invalid `asOfDate` URL param defaults to latest | Navigate to `/accounts?asOfDate=not-a-date` with V2 imported | "2026-09-30" pre-selected; table shows V2 accounts; no error |
| E2E-10 | Switching snapshot clears active filter | V1+V2 imported; filter bankName="Chase" on V2; switch to V1 | Filter inputs empty; table shows all V1 accounts |
| E2E-11 | Sort link preserves asOfDate param | V1+V2 imported; on V1 snapshot; click sort-bankName | URL contains `asOfDate=2026-08-31`; table sorted by bankName ASC; `snapshot-date-select` still shows "2026-08-31" |
| E2E-12 | Clear filter link preserves asOfDate param | V1+V2 imported; filter applied on V1; click clear link | URL contains `asOfDate=2026-08-31`; all V1 accounts shown |

---

### 5.5 E2E Regression — Existing Tests That Must Be Updated

| Existing test | Change required |
|---|---|
| `accounts.spec.ts` — all scenarios that import and then check the accounts page | After import, the redirect URL is `/accounts?asOfDate=...&importSuccess=true&importCount=N`. Tests navigate to `/accounts` after import — still works (defaults to latest snapshot). But if any test asserts `page.url()` contains no query params, update the assertion. Also: `[data-testid="snapshot-date-select"]` now appears on the page after any import — if any test asserts a strict element count or checks that `snapshot-date-select` is absent, that assertion must be removed or relaxed. |
| `account-sort.spec.ts` — sort link `href` assertions | Sort links now include `&asOfDate=YYYY-MM-DD`. Any `toHaveAttribute('href', ...)` exact-match assertions must use `toContain` or be updated with the new URL shape. |
| `account-filter.spec.ts` — `clearFilterUrl` assertions | The clear-filter link href now includes `&asOfDate=YYYY-MM-DD`. Same fix: use `toContain` rather than exact match. |
| `account-total.spec.ts` — total balance assertions | No structural change expected; verify total renders correctly with snapshot-aware accounts. |
| `csv-validation.spec.ts` — error re-render scenarios | On error re-render, `accounts` is loaded via the backward-compat `getAllAccounts(DEFAULT)` path; `snapshotDates` will be populated and `snapshot-date-select` may appear. If any test asserts the element is absent after an error, relax that assertion. |

---

## 6. Screenshot Capture

### 6.1 Capture Function

Function name: `captureFeatureE`
Output directory: `OUT_DIR/E_snapshot_versioning`

| File | UI state to capture |
|---|---|
| `01_import_success.png` | Accounts page immediately after a successful import — success banner visible, snapshot dropdown showing one entry |
| `02_multi_snapshot_dropdown.png` | Accounts page with two snapshots imported — dropdown open (or visible) showing both dates, latest pre-selected |
| `03_older_snapshot_selected.png` | Accounts page with the older snapshot selected — different account rows visible, older date shown in dropdown |
| `04_no_snapshots_empty_state.png` | Accounts page with no snapshots — no dropdown, empty-state message |
| `05_mixed_date_error.png` | Accounts page after rejecting a mixed-date CSV — `accounts-import-error-banner` visible |

---

## 7. Out of Scope

| Item | Reason |
|---|---|
| Snapshot deletion via UI | Explicitly excluded in the feature request |
| Displaying or editing `importedAt` | Existing stored field; no UI change required |
| Merging accounts across multiple snapshots | Each snapshot is independent; cross-snapshot aggregation not requested |
| Session-based snapshot selection | URL parameter is simpler and stateless; no session storage needed |
| Validating that all rows share the same `asOfDate` inside `AccountCsvRowValidator` | That check is stateful (requires knowing row 1's date); it belongs in the application service, not the stateless row validator |
| Pagination or lazy loading of snapshot dropdown | Number of snapshots is small and bounded; a full `<select>` list is sufficient |
| Snapshot diff / comparison view | Not requested |
| Sorting or filtering by `asOfDate` within a snapshot | Feature D explicitly excluded `AS_OF_DATE` from `AccountSortField`; this feature does not change that |
| Atomic rename / file-locking on snapshot writes | Single-user desktop app; concurrency is not a concern |
