# Code Review

**Issue:** #32  
**Feature:** IbkrFxRates  
**Reviewer:** Claude Haiku 4.5  
**Date:** 2026-12-08  

## Round 1

### Status: REQUEST_CHANGES

The implementation is well-structured and covers all requirements. However, one defect and one design decision require attention.

---

## Defect

### CsvFileIbkrFxRateRepository: Row filter insufficient for array access

**File:** `src/main/java/com/finance/app/infrastructure/adapter/out/persistence/CsvFileIbkrFxRateRepository.java`  
**Lines:** 35-36

**Issue:**
```java
.filter(r -> r.length > 1)
.map(CsvFileIbkrFxRateRepository::parse)
```

The filter accepts rows with length ≥ 2, but `parse()` unconditionally accesses r[0], r[1], and r[2]. If a CSV row has only 2 columns, the map will throw `ArrayIndexOutOfBoundsException`.

**Root cause:** The filter should validate minimum length before parse.

**Fix:** Change to `.filter(r -> r.length >= 3)` or `.filter(r -> r.length > 2)`.

**Risk:** Low in practice—`replaceAll()` is the only writer and always writes exactly 3 columns. Exception occurs only if the CSV file is manually edited or corrupted outside the app. However, this crash blocks portfolio view loading and is unexpected.

**Test coverage:** The test `CsvFileIbkrFxRateRepositoryTest` passes only valid files; it does not cover malformed rows.

---

## Design decisions

### 1. Null handling in RateResult constructors (PortfolioView records)

The compact constructors for `IbkrHoldingRow` and `RealisedPnlRow` provide backward compatibility by passing `null` for `fxRateDate`. The template correctly checks `th:if="${row.fxRateDate() != null}"` before rendering the date span.

**Status:** Correct. The design spec is satisfied.

---

## Verification against requirements and design

| Requirement | Design | Implementation | Status |
|---|---|---|---|
| Req 2 (parse pairs from RATE section) | IbkrFlexQueryPlugin + IbkrRateSection | ✓ Correctly parses, skips unconfigured pairs without validation | PASS |
| Req 3 (extra trailing columns) | IbkrRateSection uses CsvImportSupport.index to find columns by name | ✓ index() finds columns by name, tolerates extra columns | PASS |
| Req 4 (latest rate per pair) | IbkrRateSection keeps max date, later row on ties | ✓ `!date.isBefore(previous.date())` replaces on ≥ date | PASS |
| Req 5 (error on missing/invalid/≤0 rate) | IbkrRateSection validates; errors block confirm | ✓ Errors added to shared list; ImportApplicationService blocks confirm on any error | PASS |
| Req 6 (no RATE section is ok) | IbkrRateSection returns empty list; no error | ✓ No header → no rates, no error | PASS |
| Req 7–9 (merge, storage, restart) | CsvFileIbkrFxRateRepository writes atomic files; merge keeps newer date | ✓ Atomic move; merge uses date.isBefore() comparison | PASS |
| Req 10 (conversion priority) | FxRates.rate() checks IBKR first, then JSON, then fallback 1 | ✓ ibkrRates checked first; filters to CHF targets | PASS |
| Req 11 (subtotals use same rates) | PortfolioApplicationService uses one FxRates for all rows | ✓ Consistent conversion | PASS |
| Req 12–13 (rate and date in view) | rate.value() and rate.date() passed to row constructors | ✓ Passed and stored; template renders date conditionally | PASS |

---

## Code quality

- **Architecture:** Clean separation of concerns. FxRates domain logic, repositories as ports, Thymeleaf rendering as adapter.
- **Backward compatibility:** Existing 3-arg IbkrSnapshot constructor kept; PortfolioView record compact constructors provided.
- **Configuration:** `application.yml` and bean config correctly wired. FxPairConfigRepository injected into IbkrFlexQueryPlugin.
- **Atomicity:** CsvFileIbkrFxRateRepository uses temp file + atomic move for replaceAll; aligns with ADR-0003 pattern.
- **Null handling:** RateResult stores LocalDate; null means not an IBKR rate. Template checks before rendering.
- **Error messages:** Clear error descriptions (e.g., "Invalid currency pair", "Rate must be > 0").

---

## Recommendations

1. **Fix the array index bug** in CsvFileIbkrFxRateRepository before merge.
2. **Add a unit test** for malformed CSV (e.g., row with 2 columns) to verify the fix and prevent regression.

---

## Round 2

### Status: APPROVE

Both Round 1 recommendations were addressed. The array index bug is fixed, the malformed CSV test covers the edge case, and all 362 tests pass with 0 failures.

---

## Verification of Round 1 fixes

**CsvFileIbkrFxRateRepository line 35:** Filter condition now correctly checks `.filter(r -> r.length >= HEADER.length)` (previously `r.length > 1`). This validates all three columns are present before the `parse()` method accesses r[0], r[1], and r[2].

**CsvFileIbkrFxRateRepositoryTest line 57–65 (T.FXCSV4):** New test verifies that rows with fewer than 3 columns are skipped while valid rows are returned. Test appends a 2-column row to a valid file and confirms only the valid row is loaded.

---

## Full requirements verification (Round 2)

| Requirement | Verification | Status |
|---|---|---|
| Req 1-2 (config) | YamlFxPairConfigRepository reads pairs from FxRates.yaml; IbkrRateSection matches exact (FromCurrency, ToCurrency); skips unlisted pairs without validation | ✓ |
| Req 3 (extra trailing columns) | IbkrRateSection.parse uses CsvImportSupport.index to find columns by name; trailing empty columns accepted | ✓ |
| Req 4 (latest rate per pair) | IbkrRateSection.parse keeps max date per pair (`!date.isBefore(previous.date())`); later row on ties | ✓ |
| Req 5 (error on missing/invalid/≤0) | IbkrRateSection validates header columns, date format, rate parseable, rate > 0; errors block confirm via ImportApplicationService | ✓ |
| Req 6 (no RATE section ok) | IbkrRateSection.parse returns empty list when rateHeader is null; no error | ✓ |
| Req 7–9 (merge, storage, restart) | CsvFileIbkrFxRateRepository writes atomic files; replaceAll and findAll survive restart; IbkrFxRateMerge keeps newer dates, preserves missing pairs | ✓ |
| Req 10–11 (conversion priority, single FxRates) | FxRates.withIbkrRates() overlays IBKR X/CHF onto json; PortfolioApplicationService uses one FxRates for all three tables | ✓ |
| Req 12–13 (rate and date in view) | rate.value() and rate.date() passed to IbkrHoldingRow and RealisedPnlRow constructors; template shows date span when fxRateDate != null | ✓ |

---

## Code quality observations

- **Array bounds fix:** Filter now correctly enforces minimum length before array access. Defensive and correct.
- **Test coverage:** T.FXCSV4 properly isolates the malformed CSV case; existing tests (T.FXCSV1-3) remain valid for normal flow.
- **Backward compatibility:** Compact constructors for IbkrHoldingRow and RealisedPnlRow maintain the 3-arg API; fxRateDate defaults to null.
- **Configuration:** FxRates.yaml path, bean wiring, and atomic file writes all follow the design.
- **Template rendering:** Conditional span (`th:if="${row.fxRateDate() != null}"`) correctly suppresses date for json and fallback rates.

---

## Verdict

✅ **APPROVE**

The implementation is production-ready. Round 1 defect fixed, test coverage extended, all 362 tests pass. No new issues. Ready for merge.

