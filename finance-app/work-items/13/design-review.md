# Design Review

**Issue:** #13  
**Reviewed:** 2026-12-05  
**Reviewer:** Claude Haiku 4.5  

## Round 1

### Summary

The implementation follows the design closely and implements all required components (domain models, ports, service, adapters, controller, template). Architecture is sound: hexagonal, zero framework dependencies in domain/application layers. However, three issues require attention: (1) **CRITICAL** inconsistent error handling in position row parsing that violates Requirement 13; (2) CSV file format lacks quoted-field escaping; (3) test coverage gaps for import and IBKR data paths. The column-name blocker in handoff is noted but does not block design acceptance (parser uses named-column lookup as intended, so a schema mismatch will surface as a schema error, not silent corruption).

### Findings

#### 1. Position row parsing breaks error-collection contract (CRITICAL)

**Location:** `OpenCsvIbkrFlexQueryParser.parsePositions()` (lines 111–128)

**Issue:** Requirement 13 states: "Individual row errors (unparseable numbers, missing required field) are collected and returned as row-level errors." Trade row parsing implements this correctly with `decimalChecked()` (lines 164–172), which catches NumberFormatException and collects errors. However, position row parsing uses plain `decimal()` (line 161), which throws uncaught NumberFormatException.

**Impact:** If a position row has an unparseable number (e.g., Quantity = "abc"), the parser will crash with NumberFormatException instead of collecting the error and reporting it in a CsvRowValidationException. This breaks the user-facing error handling contract and violates the design's requirement for row-level error collection.

**Verdict:** FAIL — This must be fixed before merge. Update `parsePositions()` to use `decimalChecked()` for numeric fields (Quantity, Cost Basis, Mark Price, Position Value, Unrealised PnL) with proper error collection, matching the trade parsing pattern.

---

#### 2. CSV file persistence uses non-standard format without quoted-field handling

**Location:** `CsvFileIbkrSnapshotRepository` (lines 76–102, 136–143)

**Issue:** The repository writes position/trade data using `String.join(",")` without escaping (lines 80–85, 94–99) and reads it using `String.split(",")` without handling quoted fields (lines 117, 138). Standard CSV format allows field values to contain commas if quoted. For example, a position description "Apple Inc, Inc." would corrupt the CSV parse.

**Impact:** Data integrity risk. While the current test data likely avoids this, production use with real IBKR data could encounter descriptions, symbols, or other fields with embedded commas, causing silent data loss or parse errors on reload.

**Verdict:** FAIL — Mitigated risk. For MVP, this is acceptable if accepted as a known limitation, but it should be addressed: use a proper CSV writer (e.g., OpenCSV's CSVWriter) for `writePositions()` / `writeTrades()` and CSVReader for reads to handle quoting correctly. This aligns with the existing use of OpenCSV in `OpenCsvIbkrFlexQueryParser`.

---

#### 3. PortfolioApplicationServiceTest has incomplete coverage

**Location:** `src/test/java/.../PortfolioApplicationServiceTest.java`

**Issue:** Only 3 unit tests present (T.SVC1–3), but design table (§ Test approach, lines 143–159) lists 4 required PortfolioApplicationService scenarios. T.SVC2 (Accounts with FX rates → CHF values computed correctly) is tested, but the full happy path with IBKR holdings and realised PnL is not. The `importSnapshot()` method is also untested.

**Impact:** Medium. The integration/MockMvc tests (PortfolioControllerTest) cover the POST flow end-to-end, so the gap is in unit-level validation of IBKR aggregation logic. Not a blocker, but incomplete against design spec.

**Verdict:** ACCEPTABLE — if treated as a known test-coverage gap. Add tests for:
- `getPortfolio()` with IBKR holdings present (verify subtotal calculation).
- `getPortfolio()` with IBKR trades present (verify realised PnL calculation).
- `importSnapshot()` returns correct ImportResult.

---

#### 4. Navigation and template structure align with design ✓

**Location:** `fragments/nav.html` (line 15–18), `portfolio.html`

**Verdict:** PASS — Portfolio link is added to nav and marked active when on `/portfolio`. Template correctly branches on empty sections (lines 43, 83, 131) and marks FX fallback rows with CSS class and data-testid (lines 60–61, 104–105, 150–151). Subtotals and grand total are present. Sections are independent (Accounts and IBKR data don't require each other).

---

#### 5. SnapshotAwareAccountRepository.findLatestPerAccount() implemented ✓

**Location:** `SnapshotAwareAccountRepository` (port, line 12), `CsvFileAccountRepository.findLatestPerAccount()` (implementation, lines 68–78)

**Verdict:** PASS — Method added to port interface and implemented. Logic scans all snapshot dates (sorted descending) and collects one account per account number (by first appearance in reverse date order, which gives latest). This correctly returns the latest snapshot for each distinct account.

---

#### 6. FxRates fallback handling ✓

**Location:** `FxRates.rate()` (lines 24–26), `PortfolioApplicationService` (lines 50, 68, 81)

**Verdict:** PASS — Fallback rate (1.0) is returned for missing currencies and flagged as `isFallback: true`. Service correctly propagates flag to view rows. Template marks rows with `fx-fallback` CSS class.

---

#### 7. IBKR column name blocker noted

**Location:** `handoff.md`, line 21

**Note:** The design lists expected IBKR Flex Query CSV columns (design.md, lines 96–98). The dev implementation uses named-column lookup (OpenCsvIbkrFlexQueryParser.buildIndex(), lines 95–101), which surfaces mismatches as schema errors, not silent corruption. If a sample export reveals different column names, the parser will correctly throw `CsvSchemaException`. This is the designed behavior—no code change needed unless the actual column names differ.

**Verdict:** PASS — Design intent is preserved. If columns differ, update `OpenCsvIbkrFlexQueryParser` REQUIRED_*_COLUMNS lists and design.md accordingly.

---

### Recommendation

**REQUEST_CHANGES** pending fixes to position row error handling (item 1, CRITICAL). Item 2 (CSV quoting) can be deferred to a follow-up with explicit team acknowledgment that it's a known limitation. Item 3 (test coverage) should be addressed before E2E stage.

After fixes, expected result: **APPROVE**.
