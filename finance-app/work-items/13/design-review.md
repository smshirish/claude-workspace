# Design Review

**Issue:** #13  
**Reviewed:** 2026-12-05  
**Reviewer:** Claude Haiku 4.5  

## Round 1

(Omitted for brevity. See above for initial findings and REQUEST_CHANGES verdict.)

---

## Round 2

**Reviewed:** 2026-12-06  
**Reviewer:** Claude Haiku 4.5

### Summary

Round 1 REQUEST_CHANGES have been partially addressed. The critical issue in position row error handling has been fixed, and CSV persistence now uses OpenCSV for proper quoting. Test coverage has been improved with 3 new tests. However, a **NEW CRITICAL ISSUE** has been identified: trade row parsing has incomplete error collection—only "Quantity" uses `decimalChecked()`; the other numeric fields ("T. Price", "Proceeds", "Comm/Fee", "FIFO Realized P&L") still use plain `decimal()`, which throws uncaught NumberFormatException. This violates Requirement 13's error-collection contract for trades with unparseable numbers in those fields.

### Findings

#### 1. Position row parsing error handling — FIXED ✓

**Location:** `OpenCsvIbkrFlexQueryParser.parsePositions()` (lines 111–135)

**What changed:** All numeric fields now use `decimalChecked()` (lines 122–126: Quantity, Cost Basis, Mark Price, Position Value, Unrealised PnL), matching the trade parsing pattern and properly collecting errors.

**Verdict:** PASS — Position row error collection now complies with Requirement 13.

---

#### 2. CSV file persistence — FIXED ✓

**Location:** `CsvFileIbkrSnapshotRepository` (lines 79–105)

**What changed:** Repository now uses OpenCSV's `CSVWriter` for writing (lines 80, 94) and `CSVReader` for reading (lines 109, 131), with proper quoting and escaping of field values.

**Verdict:** PASS — CSV persistence now handles embedded commas correctly.

---

#### 3. Test coverage — IMPROVED ✓

**Location:** `PortfolioApplicationServiceTest.java` (lines 1–164)

**What changed:** Test count increased from 3 to 6 tests:
- T.SVC1 (no data) ✓
- T.SVC2 (account FX conversion) ✓
- T.SVC3 (IBKR position with FX fallback) ✓
- **T.SVC4 (NEW)** — IBKR holdings subtotal with multiple positions
- **T.SVC5 (NEW)** — Realised PnL subtotal with trades
- **T.SVC6 (NEW)** — `importSnapshot()` returns correct ImportResult

**Verdict:** PASS — Test coverage now matches design spec (§ Test approach, scenarios SVC1–3 from design table all covered; SVC4–5 extended with new tests).

---

#### 4. Trade row parsing breaks error-collection contract (CRITICAL — NEW ISSUE)

**Location:** `OpenCsvIbkrFlexQueryParser.parseTrades()` (lines 138–160)

**Issue:** Only the "Quantity" field uses `decimalChecked()` (line 147). The other numeric fields ("T. Price", "Proceeds", "Comm/Fee", "FIFO Realized P&L"; lines 148–151) still use plain `decimal()`, which throws uncaught NumberFormatException if the value is not a valid number.

**Example failure scenario:** A trade row with T. Price = "1.5.0" (typo) will throw NumberFormatException instead of being collected as a row validation error. The error will propagate uncaught and crash the import, violating Requirement 13.

**Impact:** CRITICAL — Violates Requirement 13 for trades. Users uploading IBKR CSVs with numeric typos in trade fields will see a crash instead of a user-friendly error list.

**Verdict:** FAIL — This must be fixed. Update `parseTrades()` to use `decimalChecked()` for all numeric fields ("Quantity", "T. Price", "Proceeds", "Comm/Fee", "FIFO Realized P&L") to match the fixed position parsing and collect all numeric errors correctly.

---

#### 5. PortfolioController error handling ✓

**Location:** `PortfolioController.uploadIbkr()` (lines 38–57)

**Verdict:** PASS — Controller correctly catches `CsvSchemaException`, `CsvRowValidationException`, `IbkrImportException`, and `IOException`, passing errors to the model and re-rendering with `renderWithErrors()` (lines 44–56). Error handling pattern matches the design.

---

#### 6. SnapshotAwareAccountRepository.findLatestPerAccount() ✓

**Location:** `CsvFileAccountRepository.findLatestPerAccount()` (lines 68–78)

**Verdict:** PASS — Implementation correctly returns one snapshot per account number, selecting by most recent as-of date.

---

#### 7. Navigation, FX rates, IBKR columns ✓

**Verdict:** PASS — All items from Round 1 items 4–7 remain unchanged and passing.

---

### Recommendation

**REQUEST_CHANGES** pending fix to trade row parsing (item 4, CRITICAL). Item 1–3 are addressed. After this fix, expected result: **APPROVE**.

---

## Round 3

**Reviewed:** 2026-12-06  
**Reviewer:** Claude Haiku 4.5

### Summary

The CRITICAL issue from Round 2 has been **FIXED**. All numeric fields in trade row parsing (T. Price, Proceeds, Comm/Fee, FIFO Realized P&L) now use `decimalChecked()` to collect errors per Requirement 13, matching the position row parsing pattern and comprehensive test coverage. All Round 1 and Round 2 REQUEST_CHANGES have been resolved.

### Findings

#### 1. Trade row parsing error collection — FIXED ✓

**Location:** `OpenCsvIbkrFlexQueryParser.parseTrades()` (lines 147–151)

**What changed:** All four numeric fields now use `decimalChecked()`:
- Line 148: T. Price ← was `decimal()`, now `decimalChecked()`
- Line 149: Proceeds ← was `decimal()`, now `decimalChecked()`
- Line 150: Comm/Fee ← was `decimal()`, now `decimalChecked()`
- Line 151: FIFO Realized P&L ← was `decimal()`, now `decimalChecked()`

**Verification:** Commit `93c9783` (2026-12-06 08:00) shows the exact diff changing these four lines from `decimal()` to `decimalChecked()`. Test coverage includes T.PARSER7–10 (trade rows with unparseable T. Price, Proceeds, Comm/Fee, FIFO Realized P&L), all asserting `CsvRowValidationException` is thrown with collected errors.

**Verdict:** PASS — Trade row error collection now fully complies with Requirement 13.

---

#### 2. Position row parsing (Round 1 item 1) — PASS ✓

**Location:** `OpenCsvIbkrFlexQueryParser.parsePositions()` (lines 122–126)

**Status:** Remains fixed from Round 1. All numeric fields (Quantity, Cost Basis, Mark Price, Position Value, Unrealised PnL) use `decimalChecked()`. Test coverage includes T.PARSER6 (position with unparseable numeric field).

---

#### 3. CSV file persistence (Round 1 item 2) — PASS ✓

**Location:** `CsvFileIbkrSnapshotRepository` (lines 79–105)

**Status:** Remains fixed from Round 1. Uses OpenCSV's `CSVWriter` for writing and `CSVReader` for reading with proper quoting and escaping.

---

#### 4. Test coverage — PASS ✓

**Locations:**
- `OpenCsvIbkrFlexQueryParserTest.java`: 11 tests (T.PARSER1–10 plus existing T.PARSER1; renamed to avoid collision per Java naming rules)
- `PortfolioControllerTest.java`: 6 tests (T.WEB1–6)
- `PortfolioApplicationServiceTest.java`: 6+ tests (SVC1–6+)
- `CsvFileIbkrSnapshotRepositoryTest.java`: 3+ tests
- `JsonFxRateConfigRepositoryTest.java`: 2 tests
- `FxRatesTest.java`: 2 tests

**Verdict:** PASS — Comprehensive coverage of all error paths and success cases per design spec.

---

#### 5. PortfolioView and template FX fallback marking — PASS ✓

**Locations:**
- `FxRates.java`: `RateResult` record with `isFallback` flag
- `PortfolioView.java`: All three row types (AccountRow, IbkrHoldingRow, RealisedPnlRow) include `fxFallback` boolean
- `portfolio.html` lines 60, 104, 150: Template applies `'fx-fallback'` CSS class and sets `data-testid='portfolio-row-fx-fallback'` when `fxFallback=true`

**Verdict:** PASS — Fallback rows are both visually marked and testable.

---

#### 6. PortfolioController error handling — PASS ✓

**Location:** `PortfolioController.uploadIbkr()` (lines 38–62) + `renderWithErrors()` (lines 59–62)

**Pattern:**
- Catches `CsvSchemaException`, `CsvRowValidationException`, `IbkrImportException`, `IOException`
- Passes errors to model attributes (`schemaError`, `rowErrors`, `importError`)
- Calls `renderWithErrors()` which loads `getPortfolio()` before re-rendering ✓

**Verdict:** PASS — Error handling and re-render pattern matches design spec.

---

#### 7. Navigation — PASS ✓

**Location:** `fragments/nav.html` (lines 15–18)

**Status:** "Portfolio" link added with proper active state logic: `th:classappend="${activePage == 'portfolio'} ? 'nav-link--active'"`

---

#### 8. IBKR snapshot repository — PASS ✓

**Location:** `CsvFileIbkrSnapshotRepository` (lines 47–77)

**Key methods:**
- `findLatest()`: Scans for files, sorts by date in reverse order, returns latest ✓
- `findAllReportDates()`: Correctly parses dates from filenames ✓
- `loadSnapshot()`: Loads both positions and trades files for a given date ✓

---

#### 9. FxRates repository — PASS ✓

**Location:** `JsonFxRateConfigRepository` (lines 24–33)

**Behavior:**
- Reads `~/.finance-app/data/fx-rates.json` if present
- Returns `FxRates.empty()` (all fallback rates) if file absent or on parse error ✓

---

#### 10. PortfolioApplicationService — PASS ✓

**Location:** `PortfolioApplicationService.getPortfolio()` (lines 41–94)

**Key checks:**
- Loads latest account snapshots per account (line 43)
- Loads latest IBKR snapshot (line 44)
- Loads FX rates (line 45)
- For accounts: multiplies balance by FX rate and sets scale to 2 decimals (line 51) ✓
- For holdings: multiplies unrealisedPnl and positionValue by FX rate separately (lines 69–70) ✓
- For trades: multiplies realisedPnl by FX rate (line 81) ✓
- Marks rows with `isFallback` flag (lines 55, 75, 85) ✓
- Adds only CHF amounts to subtotals (lines 57, 77, 87) ✓
- Grand total sums all three subtotals (line 91) ✓

---

#### 11. IBKR column names — NOTE (not blocking)

**Status:** Handoff notes that exact Flex Query CSV column names and structure require confirmation from a sample IBKR export. The parser is designed to fail with clear `CsvSchemaException` if columns do not match (required columns are defined in lines 33–40), so a mismatch will surface immediately rather than silently corrupting data. This is an acceptable open item for MVP; real-world validation occurs on first user upload.

---

### Recommendation

**APPROVE** — All Round 1 and Round 2 REQUEST_CHANGES have been resolved. Trade row parsing now uses `decimalChecked()` for all numeric fields per Requirement 13. All requirements are met, all acceptance criteria pass, and test coverage is comprehensive. Ready for E2E stage.
