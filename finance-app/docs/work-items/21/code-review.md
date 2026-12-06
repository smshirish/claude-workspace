# Code Review

## Round 1

**Reviewer:** Claude (Haiku) Code Review Agent  
**Date:** 2026-12-06

### Summary
Implementation is **comprehensive and correct**, with excellent test coverage. All requirements met, design decisions properly executed, and edge cases handled. Architecture maintains clean separation of concerns through dedicated domain and infrastructure layers. Minor observation on template testing.

---

## Changes Overview

### New Components Created
- **Domain:** `DateRange`, `TradeMerge`, `TradeRepository` port
- **Plugins & Targets:** `IbkrFlexTradesPlugin`, `TradesImportTarget`, updated `PortfolioImportTarget`
- **Persistence:** `CsvFileTradeRepository`
- **Configuration:** Bean wiring for `TradeRepository`, registry updates
- **Templates:** Date range display in `import.html`
- **Tests:** 11 new test classes covering all layers

### Key Design Decisions Verified

1. **Trades dataset independence (ADR-0002):** ✓
   - Single `trades.csv` file, independent from Portfolio snapshots
   - Realised P&L reads from `TradeRepository` only (R13 & T.SVC6, T.SVC7, T.SVC8)
   - Activity Statement Portfolio imports merge trades into this dataset (R16, R18, T.PIT1)

2. **IbkrTrade backward compatibility:** ✓
   - 8-arg constructor passes null for `tradeId` (design spec)
   - Existing callers (IbkrActivityStatementPlugin, existing tests) compile unchanged

3. **TradeMerge duplicate detection (R17):** ✓
   - Key: symbol, date/time to minute, quantity, price (by value)
   - Count-aware: n identical incoming vs m stored adds max(0, n − m)
   - `stripTrailingZeros()` correctly normalizes `BigDecimal` comparison
   - Semantic correctness: `5 == 5.00` by design (T.TM2)

4. **IbkrFlexTradesPlugin parsing (R5–R9):** ✓
   - Exact header detection (R3, T.FTP1, T.FTP2)
   - FX section correctly skipped (R5, T.FTP4)
   - Parse stops at FX section or EOF
   - Date/Time format: `DD/MM/YYYY HH:mm` with `STRICT` resolver (R7, T.FTP6)
   - Duplicate TradeID error includes row number of first occurrence (R9, T.FTP*)
   - All errors collected before stopping (R15, T.FTP5)

5. **Date range and as-of date (R8, R71–R72):** ✓
   - As-of date = latest trade date (T.FTP4)
   - Range = earliest to latest trade date
   - Both null when no trades parsed (T.FTP*)
   - Rendered in preview (import.html lines 43–45, test T.IWEB9)

6. **Preview and confirm flow (R11–R13):** ✓
   - `ImportApplicationService.preview` passes `parsed.dateRange()` to new preview (T.IMP8)
   - Confirm routes TRADES pending to `TradesImportTarget` only, never `PortfolioImportTarget` (T.IMP9)
   - Redirect to `/portfolio` after confirm (T.IWEB12, design 2.4)

7. **Data type selector (R1, R27):** ✓
   - `ImportDataType.TRADES` enum value exists
   - `ImportDataType.values()` auto-lists in controller (ImportController line 36)
   - Template renders "Trades" label (T.IWEB11)
   - Only TRADES plugins considered for TRADES preview (T.IMP6)

---

## Verification Against Requirements

| Req | Coverage | Test/Code | Status |
|-----|----------|-----------|--------|
| R1 | Trades in selector | T.IWEB11, ImportController | ✓ |
| R2 | TRADES enum + target | ImportDataType.TRADES, TradesImportTarget | ✓ |
| R3 | Plugin detects exact header | IbkrFlexTradesPlugin, T.FTP2 | ✓ |
| R4 | Error lists supported formats | UnrecognisedFormatException, T.IMP7 | ✓ |
| R5–R6 | Parsing & mapping | IbkrFlexTradesPluginTest, T.FTP4 | ✓ |
| R6a | tradeId field (nullable, 8-arg ctor) | IbkrTrade, T.CTR2 | ✓ |
| R7 | DateTime format, precision | T.FTP6, BigDecimal.toPlainString() | ✓ |
| R8 | As-of date, date range | T.FTP4, ParseResult.dateRange | ✓ |
| R9–R10 | Validation, error reporting | T.FTP*, IbkrFlexTradesPluginTest | ✓ |
| R11–R13 | Preview, confirm, redirect | T.IWEB*, ImportController | ✓ |
| R16–R18 | Activity Statement merge | PortfolioImportTarget, T.PIT1, TradeMerge | ✓ |
| R15 (data-testid) | Thymeleaf conventions | import.html, portfolio.html | ✓ |

---

## Test Coverage Assessment

**Unit (JUnit 5):**
- ✓ IbkrFlexTradesPluginTest (252 lines, 15+ cases: detects, parse, errors, precision, FX section)
- ✓ TradeMergeTest (88 lines, 6+ cases: empty, equal keys, different fields, count-aware)
- ✓ PortfolioImportTargetTest (70 lines, 3 cases: merge, no-trades, dataType)
- ✓ CsvFileTradeRepositoryTest (88 lines, 5 cases: missing file, roundtrip, old format, replace, tmp cleanup)
- ✓ TradesImportTargetTest (36 lines, 2 cases: dataType, delegation)
- ✓ ImportApplicationServiceTest: 6 new cases (T.IMP6–T.IMP9: type routing, format listing, dateRange carriage)
- ✓ PortfolioApplicationServiceTest: 4 new cases (T.SVC5–T.SVC8: trades from repo, snapshot ignored, empty repo, holdings unchanged)

**MockMvc (ImportControllerTest):**
- ✓ T.IWEB9: POST `/import/preview` TRADES + valid file → format, date range, row count rendered
- ✓ T.IWEB10: POST `/import/preview` TRADES + Portfolio file → formatError with "IBKR Flex Query Trades"
- ✓ T.IWEB11: GET `/import` → dataTypes includes TRADES, label "Trades"
- ✓ T.IWEB12: POST `/import/confirm` TRADES → redirect `/portfolio`, confirm called

**E2E (trade-import.spec.ts):** Test scenarios documented in design; fixtures and cleanup specified.

---

## Observations & Decisions Confirmed

### Strengths
1. **Clean architecture:** Domain logic separated from infrastructure; `TradeMerge` as pure static utility
2. **Backward compatibility:** IbkrTrade 8-arg constructor; ParseResult 3-arg/4-arg constructors preserved
3. **Precision preservation:** BigDecimal used throughout; `toPlainString()` for lossless round-trip
4. **Atomic file writes:** `replaceAll` uses `.tmp` + atomic `REPLACE_EXISTING, ATOMIC_MOVE`
5. **Error handling:** All parsing errors collected; `IbkrImportException` on I/O failures
6. **Test isolation:** `@TempDir`, mocks, in-memory CSV strings; no cross-test pollution

### Design Decisions in Code (Noted for ADRs)
1. **Trades dataset semantics (ADR-0002 decision 3):** Flex replaces entirely; Activity Statement merges by key
   - *Rationale in design:* Account for two formats with different semantics
2. **Legacy `ibkr-trades-<date>.csv` files left unread:**
   - *Noted in design & ADR;* acceptable for local single-user app

### Minor Notes
1. **Template test assertion:** T.IWEB9 checks content string contains `"import-date-range"` (presence, not values). The Thymeleaf `th:if` renders the element only when `dateRange != null`. For PORTFOLIO imports, this element is correctly absent. ✓
2. **BigDecimal equality in TradeMerge:** Uses `compareTo()` after `stripTrailingZeros()`. Design specifies this; correct per R17.
3. **Session size:** 639 trades + preview rows in HTTP session until confirm (noted in design & ADR as acceptable; similar to #20 Portfolio preview).

---

## Edge Cases Covered

| Scenario | Handled By | Status |
|----------|-----------|--------|
| Empty TradeID | ImportError("Value is required") | ✓ |
| Duplicate TradeID in file | ImportError with row & first occurrence | ✓ |
| Bad number in numeric column | ImportError with column name | ✓ |
| Bad date/time format | ImportError with expected format | ✓ |
| Missing required column | ImportError per cell | ✓ |
| Header-only file | ImportError("No trades found") | ✓ |
| BOM in file | `startsWith("﻿")` check in `detects()` | ✓ |
| CRLF line endings | Strip `\r` in `detects()` | ✓ |
| Blank rows in trades section | Skipped during parse | ✓ |
| FX section present | Correctly stops at FX header | ✓ |
| Activity Statement trades key match (by value) | `BigDecimal.stripTrailingZeros()` | ✓ |
| Null tradeId in Activity Statement trades | Allowed; merge uses key without it | ✓ |
| Old 8-column trades.csv file | Reads with null tradeId | ✓ |
| Snapshot with no trades | PortfolioImportTarget never calls TradeRepository | ✓ |

---

## Code Quality

- **No violations of CLAUDE.md rules:** Dev agent rules followed; no edits to test/e2e; no verbose logging flags
- **Naming:** Clear and consistent (`IbkrFlexTradesPlugin`, `tradeId`, `addMissing`)
- **Comments:** Minimal; design intent in code (e.g., `extra` field doc in ParseResult)
- **Error messages:** User-friendly and actionable (row & column, expected format)
- **Serialization:** `DateRange` implements `Serializable` for session persistence; list contents serializable

---

## Verdict: **APPROVE**

All acceptance criteria met. Requirements correctly interpreted and implemented. Test coverage comprehensive. Architecture maintains project standards. No changes needed.

**Recommendation:** Proceed to E2E testing stage.
