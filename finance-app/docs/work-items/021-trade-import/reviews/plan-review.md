# Design Review

**Issue:** #21  
**Status:** Closed — accepted as-is

## Alignment with requirements

All 15 requirements are addressed. The design correctly reuses #20 components (registry, controller, preview/confirm flow) while introducing minimal new infrastructure. Data type selector, format detection, parsing rules, validation logic, preview display, replace semantics and Portfolio independence are all present and match the requirements precisely.

The design correctly specifies that Activity Statement Portfolio imports continue to save `ibkr-trades-<date>.csv` files (unchanged), but Realised P&L now reads only from the independent `trades.csv` file created by the Trades import. This is an intentional behavior change driven by requirements, not a gap.

## Simplicity

The design is appropriately lean. It introduces only 4 new files (`IbkrFlexTradesPlugin`, `TradesImportTarget`, `CsvFileTradeRepository`, `DateRange`), reuses existing abstractions (`ImportFormatPlugin`, `ImportTarget`, `ImportApplicationService`), and keeps component responsibilities clear:
- Plugin detects and parses IBKR Flex trades
- Target delegates to repository
- Repository handles file I/O with atomic writes
- Application service routes by data type, unchanged from #20

The 5-arg constructor for `ParseResult` and 6-arg for `ImportPreview` preserve backward compatibility without adding complexity.

## Correctness / completeness

**Parsing and validation:** The plugin's row-by-row validation is correct—it collects all errors before returning, never stops early. Required columns are enforced. BigDecimal parsing preserves precision (no `setScale`). DateTime format and strict resolver style match the requirement. The FX section detection (stop at `Date/Time,FromCurrency,ToCurrency,Rate`) correctly bounds the trade list. BOM and CRLF handling are both specified.

**Preview:** The design correctly passes `dateRange` from `ParseResult` to `ImportPreview` and specifies the template change to render it. Error list, row highlighting, and Confirm button disable logic reuse #20 patterns.

**Confirm and routing:** `ImportApplicationService.confirm` already selects the target by `dataType()`, so no additional routing logic is needed. `PortfolioApplicationService` correctly reads from `TradeRepository.findAll()` instead of the latest snapshot's trades, keeping CHF conversion and fallback flag.

**File I/O:** `CsvFileTradeRepository.replaceAll` uses atomic moves (`Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)`) to avoid partial writes. `findAll` returns an empty list if the file is absent (no exception). Both behaviours are correct for the use case.

**Independence:** Portfolio and Trades datasets are independent by design: Trades writes only `trades.csv`, Portfolio writes `ibkr-positions-<date>.csv` and `ibkr-trades-<date>.csv`. No naming collision; no cross-reads.

## Test approach coverage

The test plan covers every acceptance criterion:
- AC1-2 (sample, FX section): E2E test 1 with 639 count and row count ✓
- AC3 (Confirm redirects to Portfolio, shows P&L): E2E test 2 ✓
- AC4 (re-import replaces): E2E test 3 ✓
- AC5 (independence): E2E test 4 ✓
- AC6-9 (error cases, all errors reported): E2E tests 5-6 and unit tests for each error type ✓
- AC10 (header-only file): E2E test 7 and unit test ✓
- AC11 (unrecognised format error): E2E test 8 ✓
- AC12 (existing Portfolio tests pass): Mentioned with note that portfolio.spec.ts setup must be updated ✓
- AC13 (error fixtures small files): Design specifies e2e/data/ directory ✓

Unit tests for `IbkrFlexTradesPlugin` cover detection edge cases (BOM, CRLF, header with extra/reordered columns, Portfolio files). Parsing tests cover negative numbers, many decimals, blank lines. Error reporting tests verify row number and column name accuracy.

The note that "Existing spec update needed" for `portfolio.spec.ts` is correct: it must import `trades_flex_valid_small.csv` before its assertions, and cleanup must delete `trades.csv`. This is not a bug in the design—the spec itself must adapt to the behaviour change (Realised P&L now reads from Trades dataset, not snapshots).

## Accepted changes applied to design.md

None. The design is complete and correct as written.

## Related ADRs

- [ADR-001: Shared table and total-row style](../../../adrs/001-shared-table-style.md). The preview and Realised P&L tables use `.table-card`, `.data-table`, `.total-row`.
- [ADR-002: Trades dataset independent from Portfolio snapshots](../../../adrs/002-trades-dataset.md). Explains the structural decision and behaviour change.

## Verdict

✓ **Approved** — Design is complete, correct and ready for implementation.
