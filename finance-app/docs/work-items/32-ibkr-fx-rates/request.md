# Request

**Issue:** #32  
**Title:** Portfolio import: FX rates from the IBKR Flex Query rate section (B-26)

## Original idea

Backlog B-26 (feature, G-A1), design notes in `docs/ideas.md` I-12 (class names there are from an older design; check against the current import plugins, e.g. `IbkrFlexQueryPlugin`).
Today only the hand-maintained `fx-rates.json` is used. The IBKR positions Flex Query can include a rate section; see `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv`: `HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate` followed by daily `DATA,RATE,...` rows for many currency pairs (e.g. `DATA,RATE,01/01/2026,MXN,CHF,0.04408`).

User modifications (2026-12-08):
- Take only the currency pairs configured in a config file `FxRates.yaml`; ignore all other pairs in the rate section.
- Use the latest FX rate per configured pair, and show the FX rate's date.
- Preserve the last FX rate: a pair's last known rate (and its date) stays in use when a later import does not contain that pair.

## Acceptance criteria

- A config file `FxRates.yaml` lists the currency pairs to take from IBKR (e.g. `USD/CHF`, `EUR/CHF`). Rate rows for pairs not listed are ignored.
- When an IBKR positions file with a `RATE` section is imported, the app keeps, per configured pair, the rate with the latest `Date/Time` in the section, together with that date.
- The last known rate per pair is preserved: a later import that has no row for a configured pair (or no `RATE` section) keeps the previously stored rate and date for that pair.
- A positions file without a `RATE` section imports as today, with no error.
- A `RATE` section with missing columns, an unparseable date or rate, or a rate ≤ 0 for a configured pair rejects the import with an error on the Import page; nothing is saved.
- The Portfolio view converts each row with the stored IBKR rate for its currency when there is one; otherwise with `fx-rates.json`; if neither has one, it falls back to 1 and marks the row as today. This applies to all tables, Accounts included.
- The FX Rate column (B-27) shows the rate used, and the date of that rate is shown (for IBKR rates the rate's `Date/Time`).
- Out of scope: the rate section of the trades Flex Query, editing `FxRates.yaml` or `fx-rates.json` in the GUI.
