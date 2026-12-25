# Plan: 021 - Trade Import (IBKR Flex Query Trades)

**Status:** `Done`  
**Linked Request:** [request.md](request.md)  
**Test plan:** [test-plan.md](test-plan.md)

## Overview

Add `ImportDataType.TRADES`, one new format plugin (`IbkrFlexTradesPlugin`), one new import target (`TradesImportTarget`) and one new repository port/adapter (`TradeRepository` / `CsvFileTradeRepository`) that stores the whole trade list in a single file. `PortfolioApplicationService` builds the Realised P&L rows from `TradeRepository` instead of the latest snapshot's trades. The #20 registry, `ImportApplicationService`, `ImportController` and preview/confirm flow keep their logic. The only #20 types that change are `ImportDataType` (new value), `ParseResult` and `ImportPreview` (a nullable date range, with the existing constructors kept), and `PortfolioImportTarget` (also adds Activity Statement trades to the Trades dataset, skipping duplicates). `IbkrTrade` gains a nullable `tradeId`.

## Components

All paths are under `src/main/java/com/finance/app/`.

### Domain

| Type | Change |
|---|---|
| `domain/model/importing/ImportDataType` | Add `TRADES("Trades", List.of("Symbol", "Date/Time", "Quantity", "Trade Price", "Proceeds", "Commission", "Realised P&L", "Currency", "Trade ID"))`. These are the domain column names from requirement 6, in that order. |
| `domain/model/importing/DateRange` (new) | `record DateRange(LocalDate from, LocalDate to) implements Serializable`. |
| `domain/model/importing/ParseResult` | Add a component `DateRange dateRange` (nullable) as the last component. Keep the existing 3-arg and 4-arg constructors, which pass `null` for the range. Existing callers and tests do not change. |
| `domain/model/importing/ImportPreview` | Add a component `DateRange dateRange` (nullable) as the last component. Keep a 6-arg constructor with the current signature that passes `null`. |
| `domain/port/out/TradeRepository` (new) | `void replaceAll(List<IbkrTrade> trades)` and `List<IbkrTrade> findAll()`. `findAll` returns an empty list when nothing is stored. |
| `domain/model/IbkrTrade` | Add a last component `String tradeId` (nullable). Keep an 8-arg constructor with the current signature that passes `null`, so `IbkrActivityStatementPlugin` and existing tests compile unchanged. |
| `domain/model/TradeMerge` (new) | Pure static helper, no I/O: `static List<IbkrTrade> addMissing(List<IbkrTrade> stored, List<IbkrTrade> incoming)`. Returns `stored` followed by the incoming trades that are not duplicates (R17). Key = symbol, `dateTime.truncatedTo(MINUTES)`, `quantity.stripTrailingZeros()`, `tradePrice.stripTrailingZeros()`. Count-aware: count stored trades per key; for each incoming trade, if its key count is > 0 decrement it and skip, else add it. Incoming order is kept. |
| `domain/model/IbkrSnapshot`, `IbkrSnapshotRepository` | Unchanged. |

### Application

| Type | Change |
|---|---|
| `application/service/ImportApplicationService.preview` | Pass `parsed.dateRange()` into the new `ImportPreview` constructor. There is no other change. Confirm already picks the target by `dataType()`. |
| `application/service/PortfolioApplicationService` | Add a constructor parameter `TradeRepository tradeRepository`. Build `pnlRows` and `realisedPnlSubtotal` from `tradeRepository.findAll()`, with the same CHF conversion and fallback flag as today. Holdings still come from `ibkrSnapshotRepository.findLatest()`, and the snapshot's `trades()` are no longer read. |
| `ImportPluginRegistry` | Unchanged. |

### Infrastructure

| Type | Change |
|---|---|
| `infrastructure/adapter/out/importing/IbkrFlexTradesPlugin` (new) | `implements ImportFormatPlugin<List<IbkrTrade>>`. `dataType()` returns `TRADES`, and `formatName()` returns `"IBKR Flex Query Trades"`. The rules are listed below. |
| `infrastructure/adapter/out/importing/TradesImportTarget` (new) | `implements ImportTarget<List<IbkrTrade>>`. `dataType()` returns `TRADES`, and `save(trades)` calls `tradeRepository.replaceAll(trades)`. |
| `infrastructure/adapter/out/importing/PortfolioImportTarget` | Constructor becomes `(IbkrSnapshotRepository, TradeRepository)`. `save(snapshot)`: `repository.save(snapshot)` as today; then, only if `snapshot.trades()` is not empty, `tradeRepository.replaceAll(TradeMerge.addMissing(tradeRepository.findAll(), snapshot.trades()))`. Flex positions snapshots have no trades, so they never touch `trades.csv` (R18). |
| `infrastructure/adapter/out/persistence/CsvFileTradeRepository` (new) | Constructor `(Path file)`. It uses the same CSV columns and value encoding as `CsvFileIbkrSnapshotRepository`'s trades files: header `symbol,dateTime,quantity,tradePrice,proceeds,commission,realisedPnl,currency,tradeId` (empty cell = null `tradeId`; a 8-column line without `tradeId` also reads as null), `BigDecimal.toPlainString()`, and ISO `LocalDateTime`. `replaceAll` creates the parent directories, writes to `<file>.tmp` and then calls `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)`. `findAll` returns `List.of()` if the file is absent. I/O failures throw `IbkrImportException`. |
| `infrastructure/config/PortfolioBeanConfig` | Add a `TradeRepository` bean: `new CsvFileTradeRepository(Path.of(ibkrDataDir).resolve("trades.csv"))`, using the existing `finance.storage.ibkr-data-dir`. Pass it into `PortfolioApplicationService`. |
| `infrastructure/config/ImportBeanConfig` | Register `new IbkrFlexTradesPlugin()` in the registry list. Add a `TradesImportTarget` bean, pass the `TradeRepository` bean into `PortfolioImportTarget`, and pass `List.of(portfolioTarget, tradesTarget)` to `ImportApplicationService`. |
| `infrastructure/adapter/in/web/ImportController` | Unchanged. The selector already lists `ImportDataType.values()`. |
| `CsvImportSupport`, `IbkrFlexQueryPlugin`, `IbkrActivityStatementPlugin`, `CsvFileIbkrSnapshotRepository` | Unchanged (they use the 8-arg `IbkrTrade` constructor). |

### Template

`templates/import.html`: after the as-of date line, add:

```html
<p th:if="${preview.dateRange() != null}">Date range:
  <strong data-testid="import-date-range"
          th:text="|${preview.dateRange().from()} to ${preview.dateRange().to()}|"></strong></p>
```

Nothing else in the template changes. The preview table, error list, row highlight and Confirm button are already driven by `preview.columns()` and `preview.errors()`. `portfolio.html` does not change.

### `IbkrFlexTradesPlugin` rules

- **Header constant:** `Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID`.
- **`detects(content)`:** strip a leading BOM. Take the first physical line, strip a trailing `\r`, and return true only if it equals the header exactly. Portfolio files (`HEADER,POST…`, `Open Positions,Header…`) do not match. A trades file is not matched by either Portfolio plugin, because their first-cell checks fail.
- **`parse(content)`:** read records with `CsvImportSupport.readLines` (it is package-private in the same package, so reuse it). Skip line 1 (the header). Stop at the first record whose first four cells are `Date/Time, FromCurrency, ToCurrency, Rate`, or at end of file. Skip blank records (all cells empty). Each remaining record is one trade row with `rowNumber = line.number()`.
- **Per row:** for each of the 9 columns, by file index 0–8 (fixed by the exact header):
  - If the cell is missing or empty, add `ImportError(row, <domain column>, "Value is required")`.
  - Quantity, Trade Price, Proceeds, Commission and Realised P&L must parse with `new BigDecimal(raw)`. If not, add `ImportError(row, col, "Not a number: '<raw>'")`. The preview value is the raw string.
  - Date/Time is parsed with `DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(STRICT)`. If it fails, add `ImportError(row, "Date/Time", "Invalid date/time '<raw>', expected DD/MM/YYYY HH:mm")`. On success, the preview value is formatted as `yyyy-MM-dd HH:mm`.
  - Symbol, Currency and Trade ID are required only. Trade ID is kept as the raw string (no number parsing).
  - A Trade ID already seen on an earlier row of the file adds `ImportError(row, "Trade ID", "Duplicate Trade ID '<raw>' (first on row <n>)")`.
  - All errors from all rows are collected. Parsing does not stop at the first error.
- **No trade rows:** add `ImportError(1, "File", "No trades found")`. The as-of date and range are `null`.
- **As-of date and range:** taken over the rows whose Date/Time parsed. The as-of date is `max.toLocalDate()`. The range is `DateRange(min.toLocalDate(), max.toLocalDate())`. The time is used as written in the file, with no timezone conversion.
- **`extra`:** when there are no errors, `ParseResult.extra` holds the `List<IbkrTrade>` built during parsing. Otherwise it is `null`.
- **`map(parsed)`:** returns `(List<IbkrTrade>) parsed.extra()`.
- **Precision:** `IbkrTrade` holds the `BigDecimal` exactly as parsed (no `setScale`). `PendingImport` stays `Serializable`, because `List.copyOf` and the records are serializable.

## Data flow / behaviour

1. **Preview.** The user selects data type "Trades", uploads the file and the browser POSTs `/import/preview`. `ImportApplicationService.preview(TRADES, content)` runs `registry.detect(TRADES, …)`, so only `IbkrFlexTradesPlugin` is considered.
   - If no plugin matches, `UnrecognisedFormatException(["IBKR Flex Query Trades"])` is thrown and the page shows the existing `import-format-error`.
   - If a plugin matches, `parse` runs, then the preview is built with `dataType`, `formatName`, `asOfDate`, `TRADES.columns()`, `rows`, `errors` and `dateRange`. The payload is `map(parsed)` only if there are no errors, and the `PendingImport` is stored in the session.
2. **Confirm.** The browser POSTs `/import/confirm`. `ImportApplicationService.confirm` selects `TradesImportTarget`, which calls `CsvFileTradeRepository.replaceAll` and overwrites `<ibkr-data-dir>/trades.csv`. The user is redirected to `/portfolio`.
3. **Portfolio page.** `PortfolioApplicationService` reads `tradeRepository.findAll()` and puts it into the Realised P&L rows and subtotal, including the grand total.
4. **Activity Statement Portfolio confirm.** `PortfolioImportTarget.save` saves the snapshot as before, then merges its trades into `trades.csv` with `TradeMerge.addMissing` (R16–R18). A Flex positions confirm leaves `trades.csv` alone.
5. **Independence.**
   - A Portfolio import writes `ibkr-positions-<date>.csv` and `ibkr-trades-<date>.csv` as before, plus the step-4 merge.
   - A Trades import writes only `trades.csv`. The name does not match the `ibkr-positions-` prefix that the snapshot repository lists, so it is never read as a snapshot.

**Behaviour change to note.** Realised P&L shows only the Trades dataset. New Activity Statement imports feed it (step 4). Existing `ibkr-trades-<date>.csv` files from before #21 are left on disk, not migrated, and no longer shown; re-importing the Activity Statement file brings them into the dataset.

## Risks / open questions

- **Duplicate matching without TradeID.** Activity Statement trades are matched on symbol, minute, quantity and price, count-aware. Two genuinely different trades with equal key values are only kept if the file has more of them than are stored. Decided by the user 2026-12-06.
- **Legacy `ibkr-trades-<date>.csv` files are left unread on disk.** There is no migration. This is acceptable for a local single-user app, and noted in handoff.
- **Session size.** 639 trades plus the preview rows are held in the HTTP session until confirm. This is similar to the #20 portfolio preview and acceptable.
- **Timezone.** The DateTime is used exactly as written in the file, with no conversion. The as-of date for the sample is 2026-12-04.

## Related ADRs

- [ADR-001: Shared table and total-row style](../../adrs/001-shared-table-style.md). The preview table and Realised P&L table keep `.table-card` / `.data-table` / `.total-row`, and no new table CSS is added.
- [ADR-002: Trades dataset independent from Portfolio snapshots](../../adrs/002-trades-dataset.md). Explains the structural decision to store trades in a separate `trades.csv` file and how Activity Statement trades are merged into it (TradeID for Flex, count-aware key match for Activity Statement).

## Agentic instructions

Guidelines for how agents should use the documents in this work item.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` (Original request) | Read for original intent. Do not modify. |
| `request.md` | Single source of truth for what to build. |
| `reviews/request-review.md` | Historical record only. Do not read unless linked from handoff. |
| `plan.md` | Single source of truth for how to build. |
| `reviews/plan-review.md` | Historical record only. Do not read unless linked from handoff. |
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
