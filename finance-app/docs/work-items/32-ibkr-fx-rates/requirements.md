# Requirements

**Issue:** #32  
**Title:** Portfolio import: FX rates from the IBKR Flex Query rate section (B-26)

## Summary

The IBKR positions Flex Query can include a rate section (`HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate` plus `DATA,RATE,...` rows). On import, the app takes the latest rate for each currency pair listed in `FxRates.yaml`, keeps it with its date, and uses it for CHF conversion in the Portfolio view. `fx-rates.json` remains the fallback.

## Questions asked

- Which pairs are taken? → Only those configured in `FxRates.yaml`.
- Which rate per pair? → The latest, shown with its date.
- What if a later import has no row for a pair? → The last known rate and date stay in use.

## Requirements

### Configuration

1. A config file `FxRates.yaml` lists the currency pairs to take from IBKR, written `FROM/TO` (e.g. `USD/CHF`, `EUR/CHF`).
2. A pair matches a rate row when `FromCurrency` = FROM and `ToCurrency` = TO. Rows for unlisted pairs are ignored, including any invalid values in them. Rates are not inverted or cross-calculated.

### Import

3. The IBKR positions import (`IBKR Flex Query` format) reads the `RATE` section when present. `Date/Time` is `DD/MM/YYYY`, as in the sample file. Extra empty trailing columns are accepted.
4. For each configured pair, the import takes the row with the latest `Date/Time` (compared as a date, not by row order).
5. The import is rejected with an error on the Import page, and nothing is saved (neither positions nor rates), when:
   - the `RATE` header lacks any of `Date/Time`, `FromCurrency`, `ToCurrency`, `Rate`; or
   - any row of a configured pair has an unparseable `Date/Time`, an unparseable `Rate`, or `Rate` ≤ 0.
6. A positions file without a `RATE` section imports as today, with no error.

### Storage

7. The rate and its date are stored per configured pair when the import is confirmed, and survive an application restart.
8. A configured pair with no row in a later import (or an import without a `RATE` section) keeps its stored rate and date.
9. A stored rate is replaced only by a rate for the same pair with the same or a later date.

### Portfolio view

10. Every row in all tables (Accounts, holdings, Realised P&L) is converted to CHF with, in this order:
    1. the stored IBKR rate for `<row currency>/CHF`;
    2. otherwise the `fx-rates.json` rate;
    3. otherwise 1, with the row marked as a fallback, as today.
11. Subtotals and the grand total use the same converted values.
12. The existing FX Rate columns (holdings, Realised P&L) show the rate actually used.
13. Where an FX Rate column shows a stored IBKR rate, the rate's date is shown with it. Rates from `fx-rates.json` and the fallback 1 show no date.

## Acceptance criteria

Unless stated otherwise, `FxRates.yaml` lists `USD/CHF` and `EUR/CHF`.

- [ ] Importing a file whose `RATE` section has `USD/CHF` rows on several dates, in any order, stores the rate and date of the latest date.
- [ ] Rows for an unlisted pair (e.g. `MXN/CHF`) are not stored and do not affect conversion, even when their date or rate is invalid.
- [ ] A row `CHF/USD` does not set a rate for `USD/CHF`.
- [ ] The sample file `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv` imports without errors.
- [ ] A file without a `RATE` section imports with no error and leaves stored rates unchanged.
- [ ] After importing `USD/CHF` and `EUR/CHF` rates, a later import containing only `USD/CHF` updates `USD/CHF` and keeps the `EUR/CHF` rate and date.
- [ ] Importing a file with an older-dated `USD/CHF` rate than the stored one keeps the stored rate and date.
- [ ] Each of these rejects the import with an error on the Import page and changes neither stored positions nor stored rates: a missing `RATE` header column; an unparseable date, an unparseable rate, a rate of 0, and a negative rate on a configured pair.
- [ ] Stored rates are still used after an application restart.
- [ ] A currency with both a stored IBKR rate and a `fx-rates.json` rate is converted with the IBKR rate, in Accounts, holdings and Realised P&L rows and in the totals.
- [ ] A currency with only a `fx-rates.json` rate is converted with it, shows no rate date, and is not marked as fallback.
- [ ] A currency with neither is converted with 1 and the row is marked as today.
- [ ] In holdings and Realised P&L, a row using an IBKR rate shows that rate and its `Date/Time`.

## Out of scope

- The rate section of the trades Flex Query.
- Editing `FxRates.yaml` or `fx-rates.json` in the GUI.
- Rate history, or converting a trade or balance with the rate of its own date.
- Adding an FX Rate column to the Accounts table.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.
