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

