# Requirements

**Issue:** #20  
**Title:** Complete portfolio import feature

## Summary

Import portfolio data from an IBKR Flex Query result. The import must follow the same design pattern as the accounts import for column mapping and anonymization.

## Questions asked

- What is the source? → IBKR Flex Query result.
- What patterns must be reused? → Column mapping and anonymization, same as accounts.
- Design first? → Yes. Implementation after design is approved.
- Where do FX rates come from? → The Flex Query's Conversion Rates section (Include currency rates = Yes). `~/.finance-app/data/fx-rates.json` is the fallback for currencies IBKR does not list.

## Requirements

1. **Import from IBKR Flex Query**  
   A user must be able to provide an IBKR Flex Query result and import the portfolio data.

2. **Column mapping**  
   Column mapping must follow the same design pattern as the accounts import.  
   The user must be able to map Flex Query columns to the expected portfolio fields in the same way accounts columns are mapped.

3. **Anonymization**  
   Anonymization must follow the same design pattern as the accounts import.  
   Sensitive fields must be anonymized using the same approach used for accounts.

4. **Consistency with accounts**  
   The overall import flow (upload/provide file → map columns → anonymize → import) must feel the same as the accounts import.

5. **FX rates from IBKR, with fx-rates.json fallback**  
   The Flex Query includes a Conversion Rates section (rates to base currency CHF).  
   - The import stores these rates with the portfolio snapshot (same report date).  
   - CHF conversion on the Portfolio screen uses, per currency: the IBKR rate from the latest snapshot first; else the rate in `~/.finance-app/data/fx-rates.json`; else the existing fallback (rate 1, row visibly marked).  
   - The Conversion Rates section is optional. If absent, conversion uses `fx-rates.json` as today.  
   - A present but malformed Conversion Rates section fails the import, like any other invalid section.

6. **Mapping isolates the app from IBKR export changes**  
   Every IBKR section used (Open Positions, Trades, Conversion Rates) goes through the mapping file.  
   - Changes to the IBKR Flex export (renamed, added or removed columns, changed section codes) are absorbed by editing the mapping file only.  
   - The parser and application code depend only on the normalized column names, never on IBKR field names.  
   - Unmapped IBKR columns and sections are ignored.  
   - A mapped column or required section missing from the export fails conversion with a clear error naming the section and column. Nothing is written.

## Acceptance criteria

- [ ] User can provide an IBKR Flex Query result.
- [ ] Column mapping works the same way as accounts.
- [ ] Anonymization works the same way as accounts.
- [ ] Portfolio data is imported successfully after mapping and anonymization.
- [ ] The flow is consistent with the accounts import pattern.
- [ ] With a Conversion Rates section, CHF values use the IBKR rate for each listed currency, even if `fx-rates.json` has a different rate.
- [ ] A currency missing from the IBKR rates but present in `fx-rates.json` uses the `fx-rates.json` rate.
- [ ] A currency in neither source uses rate 1 and the row is marked (unchanged behaviour).
- [ ] Without a Conversion Rates section, the import succeeds and conversion uses `fx-rates.json`.
- [ ] An extra column added to the IBKR export is ignored; conversion and import still succeed.
- [ ] A renamed IBKR column is handled by editing the mapping file only (no code change).
- [ ] A mapped column missing from the export fails conversion with an error naming the section and column; no output and no snapshot are written.

## Out of scope

- Changes to the accounts import itself.
- New anonymization or mapping mechanisms beyond what accounts already use.
- Portfolio view / display changes (separate work).

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.
