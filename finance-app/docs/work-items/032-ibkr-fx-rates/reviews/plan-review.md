# Design Review

**Issue:** #32  
**Status:** Closed — approved as written

## Alignment with requirements

All 13 requirements are addressed:
- **Config (Req 1-2):** `YamlFxPairConfigRepository` reads pairs from `FxRates.yaml` as `FROM/TO`; `IbkrRateSection` matches by exact `(FromCurrency, ToCurrency)` and skips unlisted pairs without validation.
- **Import (Req 3-6):** Parser accepts `dd/MM/yyyy` dates and trailing empty columns (Req 3); keeps latest row per pair with tie-breaking by file order (Req 4); rejects with shared error list when header columns missing, dates/rates unparseable, or rate ≤ 0 (Req 5); no `RATE` section → no error (Req 6).
- **Storage (Req 7-9):** `CsvFileIbkrFxRateRepository` stores to atomic-replaced file and survives restart (Req 7); `IbkrFxRateMerge` keeps pairs absent from incoming (Req 8) and replaces only on same/later date (Req 9).
- **Portfolio view (Req 10-13):** `FxRates.withIbkrRates()` overlays IBKR `/CHF` rates onto json rates for 3-tier fallback (Req 10-11); rows and totals computed from single `FxRates` instance (Req 11); `RateResult(value, isFallback, date)` with null date for json/fallback (Req 12-13); view appends `fxRateDate` span when IBKR rate used (Req 13).

## Simplicity

Design is minimal and follows established patterns:
- Extends `IbkrSnapshot` with optional 4th parameter (rates), keeping 3-arg constructor for backwards compatibility.
- `RateResult` becomes natural 3-tuple; 2-arg constructor convenience method with `date = null`.
- Pure `IbkrFxRateMerge` class (like existing `TradeMerge`).
- Overlay of IBKR onto json via `withIbkrRates()` is clean — no branching logic needed in row computation.
- No new endpoints, formats, or libraries.

## Correctness / completeness

Test approach covers all 13 acceptance criteria and error paths:
1. **Multiple dates → latest with tie-breaking:** Unit test on `IbkrFlexQueryPlugin` / `IbkrRateSection`.
2. **Unlisted pairs ignored:** Unit test with `MXN/CHF` invalid data.
3. **No inversion:** Unit test with `CHF/USD` only.
4. **Sample file:** Unit test verifies expected rates and E2E confirms import succeeds.
5. **No RATE section:** Unit test for missing section, E2E confirms rates unchanged.
6. **Partial updates (USD only):** Unit test on `IbkrFxRateMerge` ("Stored USD+EUR, incoming USD (later) → USD updated, EUR kept").
7. **Older dates rejected:** Unit test on merge ("Incoming older-dated USD → stored kept").
8. **Error rejection:** Unit tests for each error type; E2E confirms import blocked and values unchanged.
9. **Restart persistence:** Unit test on repository ("replaceAll then findAll on **new instance**").
10–13. **Portfolio conversion & display:** Integration tests on `PortfolioApplicationService` and E2E scenarios 1–5; E2E scenario 2 confirms `portfolio-fx-rate-date` visibility.

## Accepted changes applied to design.md

None. Design is approved as written.

## Verdict

✓ **Approved**

Design is comprehensive, correct, and well-aligned with requirements. All acceptance criteria and edge cases are tested. Test approach is thorough and practical.
