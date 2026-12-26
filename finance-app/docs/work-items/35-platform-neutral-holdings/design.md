# Design

**Issue:** #35

## Overview

Rename the IBKR holdings model to platform-neutral types and add a platform to each holding and each stored import. The stored file format does not change. A holdings file is named after its platform (`<platform in lower case>-positions-<id>.csv`), so IBKR imports keep the `ibkr-positions-<id>.csv` names they have today. Existing files therefore load as `IBKR` with their current ids, and no migration is needed (R5). The IBKR import formats still parse into `IbkrSnapshot` (positions, trades, FX rates). `PortfolioImportTarget` turns that into a neutral `HoldingsImport` with platform `IBKR`.

## Components

### Domain model (`domain/model/`)

| Type | Change |
|------|--------|
| `Holding` (record, new; replaces `IbkrPosition`) | `Holding(String platform, String symbol, String description, String assetClass, String currency, BigDecimal quantity, BigDecimal costBasis, BigDecimal markPrice, BigDecimal positionValue, BigDecimal unrealisedPnl, LocalDate reportDate)`. The compact constructor throws `IllegalArgumentException` when `platform` is null or blank (R1). `IbkrPosition` is deleted. |
| `HoldingsImport` (record, new) | `HoldingsImport(String platform, LocalDate reportDate, List<Holding> holdings)`. Throws `IllegalArgumentException` when `platform` is null or blank, or when a holding's platform is not equal to `platform`, so each import has exactly one platform (R2). Copies `holdings` with `List.copyOf`. |
| `HoldingsImportRecord` (record, new) | `HoldingsImportRecord(String id, LocalDate date, LocalDateTime importedAt, String platform)` plus `ImportRecord toImportRecord()`. This is an entry in the import list (R2). The selector template keeps using `id()`, `date()` and `importedAt()`. |
| `IbkrSnapshot` | Stays as the IBKR parse payload (R3: import formats). `positions` becomes `List<Holding>`. Adds `public static final String PLATFORM = "IBKR"`. |
| `PortfolioView.IbkrHoldingRow` → `PortfolioView.HoldingRow` | Renamed. `String platform` becomes the first component of both the canonical and the 13+1-argument constructor. The accessors `ibkrHoldingRows()` → `holdingRows()` and `ibkrHoldingsSubtotalChf()` → `holdingsSubtotalChf()` are renamed too. Values and `holdingsAsOf()` are unchanged. |

`ImportRecord` and `ImportSelection` are unchanged; accounts use them too.

### Ports

| Port | Change |
|------|--------|
| `domain/port/out/HoldingsRepository` (new; replaces `IbkrSnapshotRepository`, which is deleted) | `String save(HoldingsImport holdingsImport, LocalDateTime importedAt)` returns the new import id. `List<HoldingsImportRecord> findAllImports()` lists in `ImportSelection.order` order. `Optional<HoldingsImport> findLatest()` uses `ImportSelection.defaultOf`. `Optional<HoldingsImport> findByImportId(String importId)`. The unused `save(IbkrSnapshot)` and `findAllReportDates()` are dropped. |
| `domain/port/out/TradeRepository` | Adds `void saveImportTrades(String importId, List<IbkrTrade> trades)`. It writes the per-import `ibkr-trades-<id>.csv` that ADR-0002 keeps for Activity Statement imports, which today `CsvFileIbkrSnapshotRepository` writes. The file is still written when the list is empty (header only), as today. |
| `domain/port/in/GetPortfolioUseCase` | `getPortfolioImports()` returns `List<HoldingsImportRecord>`. `getPortfolio(String importId)` is unchanged. |

### Adapters

- **`CsvFileHoldingsRepository`** (`adapter/out/persistence/`, replaces `CsvFileIbkrSnapshotRepository`):
  - File per import: `<key>-positions-<id>.csv`, where `key = platform.toLowerCase(Locale.ROOT)`. The id scheme follows ADR-0008 (`ImportFileNames`). The header and columns are exactly today's `POSITIONS_HEADER`; the file has no platform column.
  - `save`: rejects a platform that does not match `[A-Z0-9]+` with `IllegalArgumentException`, because only such a name survives the lower-case file name and its upper-case reading back. `IBKR` matches. The new id must not clash with any existing holdings import of any platform: pass `ImportFileNames.newId` the prefixes of all platforms present plus its own.
  - `findAllImports`: lists files matching `^([a-z0-9]+)-positions-` and parses each with `ImportFileNames.parse(name, key + "-positions-")`. `platform = key.toUpperCase(Locale.ROOT)`. Only file names are read, never file contents (R2). Bare-date and date-plus-stamp names both match, so the pre-existing `ibkr-positions-<date>.csv` and `ibkr-positions-<date>_<stamp>.csv` files list as `IBKR` with unchanged ids (R5). Files are only read, never rewritten or renamed.
  - Load: rows are parsed as today (`reportDate` falls back to the file date), and each `Holding` gets the import's platform.
  - I/O errors throw `RepositoryException`, not `IbkrImportException`.
- **`CsvFileTradeRepository`**: implements `saveImportTrades`. It moves the trades writer and `TRADES_HEADER` here from the old snapshot repository.
- **`CsvImportSupport.toPosition`** → `toHolding`: builds `Holding` with `IbkrSnapshot.PLATFORM` (R4). `IbkrFlexQueryPlugin` and `IbkrActivityStatementPlugin` change only their types. Preview and confirm are unchanged.
- **`PortfolioImportTarget`** (still `ImportTarget<IbkrSnapshot>`): `id = holdingsRepository.save(new HoldingsImport(IbkrSnapshot.PLATFORM, p.reportDate(), p.positions()), now)`, then `tradeRepository.saveImportTrades(id, p.trades())`. The `trades.csv` merge and the FX rate merge stay as they are.
- **`PortfolioApplicationService`**: depends on `HoldingsRepository`. `build(Optional<HoldingsImport>)` creates `HoldingRow`s with `holding.platform()`. The calculations are unchanged.
- **`PortfolioController`**: `imports = getPortfolioImports()`, then `ImportSelection.resolve(imports.stream().map(HoldingsImportRecord::toImportRecord).toList(), importId, null)`. The model attributes are unchanged, and `portfolioImports` holds the `HoldingsImportRecord` list. Sorting and filtering use `HoldingRow`. `HoldingsQuery` changes only its type.
- **`portfolio.html`**: the Platform cell `<td>IBKR</td>` becomes `<td th:text="${row.platform()}"></td>` (R6). Rename the accessors `ibkrHoldingRows()` → `holdingRows()` and `ibkrHoldingsSubtotalChf()` → `holdingsSubtotalChf()`. The section title, empty-state text and stale text keep "IBKR" (B-44), and no `data-testid` changes.
- **`PortfolioBeanConfig` / `ImportBeanConfig`**: wire `CsvFileHoldingsRepository` in place of the old bean.

## Data flow / behaviour

1. **Import (R4):** an IBKR file is parsed into an `IbkrSnapshot` whose positions are `Holding(platform="IBKR", …)`. On confirm, `PortfolioImportTarget` calls `HoldingsRepository.save(HoldingsImport("IBKR", …), now)`, which writes `ibkr-positions-<id>.csv`. It then calls `TradeRepository.saveImportTrades(id, trades)`, which writes `ibkr-trades-<id>.csv`. The file names and contents are the same as today.
2. **List (R2):** `findAllImports` scans file names and returns `HoldingsImportRecord(id, date, importedAt, platform)`.
3. **View (R6, R7):** the controller resolves the selection as today. The service loads the `HoldingsImport` and builds `HoldingRow`s that carry the platform, and the template prints `row.platform()`. With IBKR data only, every row, total and order is the same as before.
4. **Existing data (R5):** existing `ibkr-positions-*.csv` files are exactly the new IBKR format, so they load as `IBKR` with their current ids. Nothing is written to them.

## Test approach

The Unit Test Agent writes the tests; types not in the code yet go to `missing-types.md` (ADR-0006). Existing tests are renamed or adjusted for the new types only, and their expected values stay the same (R7). No tests are written for plain records except the validation in `Holding` and `HoldingsImport`.

### Unit

- `HoldingTest`: a null, empty or blank platform is rejected; `"IBKR"` is accepted (R1).
- `HoldingsImportTest`: a blank platform is rejected; a holding whose platform differs from the import's is rejected; an empty holdings list is accepted (R1, R2).
- `CsvFileHoldingsRepositoryTest` (replaces `CsvFileIbkrSnapshotRepositoryTest` and `…ImportsTest`), using a `@TempDir`:
  - Saving an `IBKR` import writes `ibkr-positions-<date>_<stamp>.csv` with today's header and returns that id. Loading it by id gives the same holdings, each with platform `IBKR`.
  - `findAllImports` returns the platform of each import (R2).
  - A pre-existing `ibkr-positions-2026-12-30.csv` (bare date) and a pre-existing `ibkr-positions-2026-12-04_20261225T143012345.csv` written as raw text are listed as `IBKR` with ids `2026-12-30` and `2026-12-04_20261225T143012345`. Each loads through `findByImportId`, and its bytes and last-modified time are unchanged afterwards (R5).
  - A `ubs-positions-2026-12-04.csv` file lists and loads with platform `UBS` (neutral storage).
  - `save` rejects the platforms `"Ubs"` and `"A/B"`.
  - Two imports in the same millisecond get different ids.
  - The existing order, default-selection and `reportDate` fallback cases are kept with the same expected values.
- `CsvFileTradeRepositoryTest`: `saveImportTrades` writes `ibkr-trades-<id>.csv` with the header and rows, and writes a header-only file for an empty list.
- `PortfolioImportTargetTest`: confirming an `IbkrSnapshot` saves a `HoldingsImport` with platform `IBKR` and its positions, and passes the returned id to `saveImportTrades`. The `trades.csv` and FX merges are unchanged.
- `IbkrFlexQueryPluginTest` and `IbkrActivityStatementPluginTest`: every parsed holding has platform `IBKR`, and the other expected values are unchanged (R4).
- `PortfolioApplicationServiceTest`: holding rows carry the stored platform (one test uses `UBS`), and `getPortfolioImports` passes on the repository's records with their platform. All CHF and subtotal expectations are unchanged.
- `HoldingsQueryTest`: type rename only.

### Integration / MockMvc

- `PortfolioColumnsWebTest`: with a stubbed holding of platform `UBS`, the Platform cell shows `UBS`; with `IBKR`, it shows `IBKR` (R6).
- `PortfolioImportSelectorWebTest`, `PortfolioSortFilterWebTest`, `PortfolioFxRateDateWebTest`, `ScreenFormattingWebTest`, `PortfolioControllerTest`: their stubs use `HoldingsImportRecord` and `HoldingRow`, and their assertions are unchanged (R7).
- `ImportControllerTest`: upload, preview and confirm of both IBKR formats behave as before (R4).

### E2E

The backend runs on a port other than 8080, with an empty temporary data folder, never `~/.finance-app/data` (see handoff). The existing specs `portfolio.spec.ts`, `portfolio-fx-platform-columns.spec.ts`, `portfolio-sort-filter.spec.ts`, `imported-at-snapshots.spec.ts`, `import.spec.ts`, `trade-import.spec.ts`, `ibkr-fx-rates.spec.ts` and `screen-formatting.spec.ts` must pass unchanged (R7). New spec `platform-neutral-holdings.spec.ts`:

1. Upload and confirm a Flex Query fixture. On the Portfolio page, every holding's Platform cell shows `IBKR`.
2. Upload and confirm an Activity Statement fixture. Its holdings also show `IBKR` (R4).
3. Before the backend lists imports, copy a bare-date `ibkr-positions-<date>.csv` and a stamped `ibkr-positions-<date>_<stamp>.csv` into the data folder. Open `/portfolio?importId=<date>` and `/portfolio?importId=<date>_<stamp>`. Both select their import and show `IBKR` in the Platform column. Afterwards, the file contents are byte-identical to the fixtures (R5).

Screenshots (`tools/screenshots/capture.mjs`, new function, own `<letter>_platform_neutral_holdings` folder):

- Portfolio page after a Flex Query import, with the holdings table and Platform column visible.
- Portfolio page with a pre-existing bare-date import selected in the import selector.

## Risks / open questions

- The platform name in storage is limited to `[A-Z0-9]+`, because the file name carries it in lower case. B-43 (neutral CSV) must normalise or reject other names. This is recorded in the handoff.
- Ids are unique across platforms only through the collision check in `save`. B-44 will list several platforms together and relies on that.
- The template and the view keep "IBKR" in the section title, empty text and stale text until B-44.

## Related ADRs

- [ADR-0008: Per-import snapshot files with timestamped identifiers](../../adr/0008-per-import-snapshot-files.md): id and file-name scheme, legacy bare-date ids.
- [ADR-0009: Platform-keyed holdings file naming](../../adr/0009-platform-keyed-holdings-files.md): file naming with platform prefixes, `[A-Z0-9]+` constraint, backward compatibility.
- [ADR-0002: Trades dataset](../../adr/0002-trades-dataset.md): per-import `ibkr-trades-<id>.csv` kept; `trades.csv` stays the P&L source.
- [ADR-0006: Tests declare missing types](../../adr/0006-tests-declare-missing-types.md)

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
