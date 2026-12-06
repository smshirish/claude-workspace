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
