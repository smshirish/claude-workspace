# Work Item: 032 - Portfolio import: FX rates from the IBKR Flex Query rate section (B-26)

**Status:** `Done`  
**Created:** 2026-12-08  
**Issue:** #32  
**Title:** Portfolio import: FX rates from the IBKR Flex Query rate section (B-26)

## 1. Objective

The IBKR positions Flex Query can include a rate section (`HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate` plus `DATA,RATE,...` rows). On import, the app takes the latest rate for each currency pair listed in `FxRates.yaml`, keeps it with its date, and uses it for CHF conversion in the Portfolio view. `fx-rates.json` remains the fallback.

## 2. Context & Background

### Questions asked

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

## 3. Acceptance Criteria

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

## 4. Constraints & Out of Scope

- The rate section of the trades Flex Query.
- Editing `FxRates.yaml` or `fx-rates.json` in the GUI.
- Rate history, or converting a trade or balance with the rate of its own date.
- Adding an FX Rate column to the Accounts table.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

## Original request

### Original idea

Backlog B-26 (feature, G-A1), design notes in `docs/ideas.md` I-12 (class names there are from an older design; check against the current import plugins, e.g. `IbkrFlexQueryPlugin`).
Today only the hand-maintained `fx-rates.json` is used. The IBKR positions Flex Query can include a rate section; see `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv`: `HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate` followed by daily `DATA,RATE,...` rows for many currency pairs (e.g. `DATA,RATE,01/01/2026,MXN,CHF,0.04408`).

User modifications (2026-12-08):
- Take only the currency pairs configured in a config file `FxRates.yaml`; ignore all other pairs in the rate section.
- Use the latest FX rate per configured pair, and show the FX rate's date.
- Preserve the last FX rate: a pair's last known rate (and its date) stays in use when a later import does not contain that pair.

### Acceptance criteria

- A config file `FxRates.yaml` lists the currency pairs to take from IBKR (e.g. `USD/CHF`, `EUR/CHF`). Rate rows for pairs not listed are ignored.
- When an IBKR positions file with a `RATE` section is imported, the app keeps, per configured pair, the rate with the latest `Date/Time` in the section, together with that date.
- The last known rate per pair is preserved: a later import that has no row for a configured pair (or no `RATE` section) keeps the previously stored rate and date for that pair.
- A positions file without a `RATE` section imports as today, with no error.
- A `RATE` section with missing columns, an unparseable date or rate, or a rate ≤ 0 for a configured pair rejects the import with an error on the Import page; nothing is saved.
- The Portfolio view converts each row with the stored IBKR rate for its currency when there is one; otherwise with `fx-rates.json`; if neither has one, it falls back to 1 and marks the row as today. This applies to all tables, Accounts included.
- The FX Rate column (B-27) shows the rate used, and the date of that rate is shown (for IBKR rates the rate's `Date/Time`).
- Out of scope: the rate section of the trades Flex Query, editing `FxRates.yaml` or `fx-rates.json` in the GUI.
