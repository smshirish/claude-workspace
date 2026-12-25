# Design

**Issue:** #34

## Overview

Each confirmed accounts or portfolio import is written to its own file whose name carries the report/as-of date and the confirm timestamp. The repositories list these files as `ImportRecord`s (id, date, imported-at). A pure domain helper `ImportSelection` orders the records (R13), picks the default (R6) and resolves a URL `importId` (R10). Both controllers use it; the Portfolio view gains a selector, the Accounts selector switches from dates to imports. Legacy files (`accounts_<date>.csv`, `ibkr-positions-<date>.csv`) are read as imports whose id is the bare date (R9). Trades rows gain an `importedAt` column; the store stays one merged/replaced file (R3, ADR-0002).

The timestamp is taken at confirm time by the import targets from the existing `Clock` bean (not at preview/parse time).

## Components

### Domain (`domain/model`)

- **New `record ImportRecord(String id, LocalDate date, LocalDateTime importedAt)`** — `date` = as-of date (accounts) or report date (portfolio); `importedAt` is `null` when unknown (legacy portfolio). Data record only.
- **New `final class ImportSelection`** — pure logic, no framework:
  - `static List<ImportRecord> order(List<ImportRecord>)` — `importedAt` descending; unknown `importedAt` after all known ones, those by `date` descending; remaining ties by `id` descending (R13).
  - `static Optional<ImportRecord> defaultOf(List<ImportRecord>)` — records with the max `date`; of those, the first by `order` (R6). Note: this can differ from the first entry of `order` (an older report imported later).
  - `static ImportSelection resolve(List<ImportRecord> imports, String importId, LocalDate asOfDate)` — returns the record whose id equals `importId`; else, if `asOfDate` is non-null, that date's first record by `order` (keeps old `?asOfDate=` links working); else the default. Unknown, malformed or blank ids fall through silently (R10). Empty list → `selected` `null`.
  - Instance accessors: `ImportRecord selected()`, `boolean isDefault()` (`selected` equals `defaultOf`).
- **`IbkrTrade`** — add trailing component `LocalDateTime importedAt` (nullable); keep the existing 8- and 9-arg constructors (pass `null`); add `IbkrTrade withImportedAt(LocalDateTime)`. `TradeMerge.Key` is unchanged, so de-duplication ignores `importedAt`.

### Ports

- `IbkrSnapshotRepository`
  - replace `save(IbkrSnapshot)` with `save(IbkrSnapshot snapshot, LocalDateTime importedAt)`.
  - add `List<ImportRecord> findAllImports()` (ordered per `ImportSelection.order`).
  - add `Optional<IbkrSnapshot> findByImportId(String id)`.
  - `findLatest()` now returns the `defaultOf` import. `findAllReportDates()` unchanged (distinct dates).
- `SnapshotAwareAccountRepository`
  - replace `saveSnapshot(List<BankAccount>, LocalDate)` with `saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate, LocalDateTime importedAt)`.
  - add `List<ImportRecord> findAllImports()` and `List<BankAccount> findByImportId(String id)` (empty list if unknown).
  - `findByAsOfDate(date)` returns that date's most recent import; `findAllAsOfDates()` returns distinct dates; `findLatestPerAccount()` therefore uses each date's most recent import (R11).
- `GetPortfolioUseCase` — add `PortfolioView getPortfolio(String importId)` (unknown/null → `findLatest`) and `List<ImportRecord> getPortfolioImports()`. `getPortfolio()` delegates with `null`.
- New `domain/port/in/GetAccountImportsUseCase` — `List<ImportRecord> getAccountImports()`.
- `SnapshotAwareGetAllAccountsUseCase` — add `List<BankAccount> getAllAccountsForImport(AccountSortCriteria criteria, String importId)`.
- `SnapshotAwareFilterAccountsUseCase` — add `List<BankAccount> filterAccountsForImport(AccountFilterCriteria criteria, String importId)`.

### Application (`application/service`)

- `PortfolioApplicationService` — implements the new methods. Holdings come from `findByImportId(importId)` or `findLatest()`; accounts (`findLatestPerAccount`), trades (`tradeRepository.findAll`) and FX (stored rates) are unchanged whichever import is chosen (R11).
- `AccountApplicationService` — implements `GetAccountImportsUseCase` and the two `…ForImport` methods via `snapshotRepo.findByImportId`; same sort/filter code as the date overloads.

### Infrastructure

- **File naming / id** (both repositories): new imports are `accounts_<yyyy-MM-dd>_<stamp>.csv`, `ibkr-positions-<yyyy-MM-dd>_<stamp>.csv` and `ibkr-trades-<yyyy-MM-dd>_<stamp>.csv`, `stamp` = `importedAt` as `yyyyMMdd'T'HHmmssSSS`. If the file already exists, append `-2`, `-3`, … Id = file-name part after the prefix, without `.csv` (e.g. `2026-12-04_20261225T143012345`). Legacy files have id `<yyyy-MM-dd>`. Ids are only ever looked up in the listing (never used to build a path from user input), so no path traversal is possible. Files whose name does not parse are ignored, as today.
- `CsvFileAccountRepository` — writes rows with `importedAt` = the given timestamp. Record `importedAt`: from the stamp for new files; for legacy files the max `importedAt` of its rows (R9). Row format unchanged.
- `CsvFileIbkrSnapshotRepository` — record `importedAt` from the stamp; `null` for legacy files. Positions/trades CSV content unchanged. Never uses file modification time (R9).
- `CsvFileTradeRepository` — header gains a 9th column `importedAt`; written as ISO date-time or empty; reading accepts 8-column legacy rows and empty values as `null`.
- `AccountsImportTarget` — gets `Clock`; `now = LocalDateTime.now(clock).truncatedTo(MILLIS)`; stamps rows with a new `BankAccount.withImportedAt(LocalDateTime)` and calls `saveSnapshot(accounts, asOfDate, now)` (both anonymised and plain paths; compensation unchanged, ADR-0003).
- `PortfolioImportTarget` — gets `Clock`; calls `repository.save(payload, now)`; incoming trades are stamped with `now` before `TradeMerge.addMissing` (existing rows keep theirs).
- `TradesImportTarget` — gets `Clock`; stamps every trade with `now`, then `replaceAll` (replace semantics unchanged, ADR-0002).
- `ImportBeanConfig` — pass the `Clock` bean to the three targets.
- `BankAccount` — add `withImportedAt(LocalDateTime)`.

### Web

- `PortfolioController` — new `@RequestParam(required=false) String importId`. `imports = getPortfolioImports()`, `sel = ImportSelection.resolve(imports, importId, null)`, `getPortfolio(sel.selected() == null ? null : sel.selected().id())`. Model adds `portfolioImports`, `selectedImportId`, `selectedImport`. `holdingsStale` = existing rule **and** `sel.isDefault()` (R12).
- `AccountController` — new `importId` param; keeps `asOfDate` param as fallback. `imports = getAccountImports()`, `sel = ImportSelection.resolve(imports, importId, parsed asOfDate or null)`; data via `getAllAccountsForImport` / `filterAccountsForImport`. Model adds `accountImports`, `selectedImportId`, `selectedImport`; `snapshotDates`/`selectedAsOfDate` kept for existing template bits (`selectedAsOfDate` = `selectedImport.date()`). `clearFilterUrl` carries `importId` instead of `asOfDate`.
- Labels (formatting per ADR-0007, via `@fmt`):
  - Imported-at text: `@fmt.dateTime(importedAt)` or `unknown` when `null`.
  - Portfolio option: `Imported <imported-at> · report <dd.MM.yyyy>`.
  - Accounts option: `Imported <imported-at> · as of <dd.MM.yyyy>`.
  - Display line: `Imported: <imported-at>`.
- `portfolio.html`
  - New selector above the filter form, rendered only when `portfolioImports` is non-empty: `<form method="get" action="/portfolio" data-testid="portfolio-import-form">` with `<select name="importId" data-testid="portfolio-import-select" onchange="this.form.submit()">`, options `th:attr="data-testid='portfolio-import-option-' + ${r.id()}"`, selected = `selectedImportId`; hidden `sortField`, `sortDir`, `symbol`, `assetClass` (R8).
  - `<p data-testid="portfolio-imported-at">` next to the holdings as-of line (R7).
  - Filter form: hidden `importId`; sort links and the clear link add `importId=${selectedImportId}` (R8).
- `accounts.html`
  - `snapshot-date-select` keeps its `data-testid`; `name` becomes `importId`, options iterate `accountImports` (value = id, `th:attr` `data-testid='snapshot-import-option-' + id`), selected = `selectedImportId`. Hidden inputs add `bankName`, `accountNumber`, `accountType` (R8).
  - `<p data-testid="accounts-imported-at">` under the selector (R7).
  - Filter form hidden input and sort links switch from `asOfDate` to `importId`.

## Data flow / behaviour

1. **Confirm accounts import:** `ImportApplicationService.confirm` → `AccountsImportTarget.save` → `now` from clock → rows stamped → `saveSnapshot(…, now)` → new file `accounts_<asOf>_<stamp>.csv`; earlier files untouched (R1, R2).
2. **Confirm portfolio import:** `PortfolioImportTarget.save` → `save(snapshot, now)` → new positions + trades files with stamp; stamped trades merged into `trades.csv`; FX merged as today (R1–R3).
3. **Confirm trades import:** stamped trades replace `trades.csv` (R1, R3).
4. **GET /portfolio[?importId=…]:** list imports → resolve selection → holdings of that import, accounts/P&L/FX as today → stale only when showing default (R4, R6, R10–R12).
5. **GET /accounts[?importId=…|?asOfDate=…]:** list imports → resolve → that import's rows, sorted/filtered (R5, R6, R8, R10).
6. **Default with one import per date** = today's output, since `defaultOf` then picks the single file of the latest date (R6).

## Test approach

### Unit (JUnit, no Spring)

`ImportSelection`
- order: known imported-at descending; unknown after known, by date descending; equal imported-at by id descending (R13).
- defaultOf: latest date wins even when an older date was imported later; latest date imported twice → newer import; empty list → empty (R6).
- resolve: matching id → that record, `isDefault` false for an earlier one; `null`, blank, unknown and malformed (`../x`, `2026-13-45`) ids → default; `asOfDate` fallback → that date's newest import; unknown `asOfDate` → default; empty list → `selected` null (R10).

`CsvFileAccountRepository` (temp dir)
- `saveSnapshot` twice for the same as-of date → two files, two `ImportRecord`s, first file's rows unchanged (R2).
- record `importedAt` = given timestamp; rows carry it (R1).
- legacy `accounts_<date>.csv` → id `<date>`, `importedAt` = max row `importedAt` (R9).
- `findByImportId` unknown → empty; `findByAsOfDate` → newest import of the date; `findLatestPerAccount` uses newest import per date (R11).
- same-millisecond collision → `-2` suffix, both listed.

`CsvFileIbkrSnapshotRepository` (temp dir)
- save twice same report date → two imports, first holdings unchanged (R2).
- legacy `ibkr-positions-<date>.csv` → id `<date>`, `importedAt` null, listed after known ones (R9, R13).
- `findLatest` = `defaultOf`; `findByImportId` unknown → empty.

`CsvFileTradeRepository`
- round-trip of `importedAt`; legacy 8-column file and empty value read as `null` (R1, R9).

Import targets (mocked ports, fixed `Clock`)
- `AccountsImportTarget`: passes clock time to `saveSnapshot` and on rows, plain and anonymised paths (R1).
- `PortfolioImportTarget`: `save(snapshot, now)`; merged incoming trades stamped, stored trades keep theirs (R1, R3).
- `TradesImportTarget`: all trades stamped, `replaceAll` called once (R1, R3).

`PortfolioApplicationService` (mocked ports)
- `getPortfolio(id)` uses `findByImportId`; unknown → `findLatest`; realised P&L from `tradeRepository.findAll`, accounts from `findLatestPerAccount`, FX from current stored rates regardless of import (R11).

`AccountApplicationService`
- `getAllAccountsForImport` / `filterAccountsForImport` read `findByImportId` and apply sort/filter.

### MockMvc (`@WebMvcTest`, mocked use cases)

`PortfolioController`
- model has `portfolioImports`, `selectedImportId`; option labels show `dd.MM.yyyy HH:mm` and report date; legacy option shows `unknown` (R4, R9).
- `?importId=<earlier>` → `getPortfolio(<earlier>)`, `portfolio-imported-at` shows that import's time (R4, R7).
- `?importId=bogus` and `?importId=../../etc` → 200, default import (R10).
- stale: default stale → `portfolio-stale-warning` present; earlier import chosen (old report date) → absent (R12).
- sort links, clear link and filter form carry `importId`; selector form carries sort/filter hidden fields (R8).
- no imports → no selector, page renders as today.

`AccountController`
- options listed newest first with imported-at and as-of; `accounts-imported-at` shown (R5, R7).
- `?importId=` selects that import; `?asOfDate=` still works; bogus `importId` → 200 default (R10).
- selector form has hidden sort and filter fields; sort links and filter form carry `importId` (R8).

### E2E (Playwright, `e2e/tests/imported-at-snapshots.spec.ts`)

Fixtures are imported through the GUI import flow (`/import`).

1. Accounts: import the same as-of date twice with different balances → selector has two entries for that date, newest first, each with date+time; choosing the older one shows the first balances (R2, R5).
2. Accounts: no selection → newest import of the latest as-of date shown; `accounts-imported-at` visible (R6, R7).
3. Accounts: apply a filter and sort, then change the import → filter inputs and sort indicator kept; then sort again → import kept (R8).
4. Portfolio: import the same report date twice → `portfolio-import-select` lists both, newest first, with imported-at and report date; choosing the older shows its holdings (R2, R4).
5. Portfolio: default view equals latest import; `portfolio-imported-at` visible (R6, R7).
6. Portfolio: filter by symbol + sort, switch import → filter/sort kept; sort again → import kept (R8).
7. Portfolio: earlier import with a report date older than 14 days chosen → no `portfolio-stale-warning`; realised P&L and accounts tables unchanged vs default (R11, R12).
8. `/portfolio?importId=bogus` and `/accounts?importId=bogus` → 200, default view (R10).
9. Legacy: a pre-placed legacy `ibkr-positions-<date>.csv` fixture appears in the selector labelled `unknown` (R9) — only if the E2E fixture setup can place files in the data dir; otherwise covered by unit/MockMvc tests.

### Screenshots (`tools/screenshots/capture.mjs`, `captureFeatureQ`, dir `Q_imported_at_snapshots`)

- `01_portfolio_import_selector_open` — Portfolio selector with two imports of the same report date.
- `02_portfolio_earlier_import` — earlier import chosen, `portfolio-imported-at` visible, no stale warning.
- `03_accounts_import_selector` — Accounts selector listing imports with imported-at and as-of.
- `04_accounts_earlier_import_filtered` — earlier accounts import with a filter and sort applied.

## Risks / open questions

- `importedAt` uses the server's default zone (`Clock.systemDefaultZone`), same as existing rows.
- Legacy accounts rows' `importedAt` is the preview (parse) time, not the confirm time; used as-is per R9.
- Option `data-testid`s embed the id (contains only `[0-9A-Za-z_-]`), so they are valid attribute values.

## Related ADRs

- [ADR-0002: Trades dataset independent from Portfolio snapshots](../../adr/0002-trades-dataset.md) — trades stay one file; replace/merge semantics unchanged.
- [ADR-0003: In-app anonymisation on confirm](../../adr/0003-anonymisation-on-confirm.md) — accounts save path and compensation unchanged.
- [ADR-0006: Tests declare missing types](../../adr/0006-tests-declare-missing-types.md) — new types/members above go through `missing-types.md`.
- [ADR-0007: Screen formatting rules](../../adr/0007-screen-formatting.md) — date and date-time formats in labels.
- [ADR-0008: Per-import snapshot files with timestamped identifiers](../../adr/0008-per-import-snapshot-files.md) — snapshots named `<entity>_<date>_<stamp>.csv`; legacy files id'd by bare date.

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
