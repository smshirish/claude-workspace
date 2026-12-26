# Requirements

**Issue:** #35  
**Title:** Platform-neutral holdings model (B-42)

## Summary

Holdings and portfolio imports carry the platform they come from, so that later items can add other platforms. IBKR stays the only source in this item, and the app looks and behaves as before.

## Requirements

1. **Platform on positions.** Every holding has a platform name. It is required and not blank.
2. **Platform on imports.** Every stored portfolio import has exactly one platform, available when imports are listed without opening the chosen import in the view.
3. **Neutral model.** The types for a holding, a portfolio import and its storage are not specific to IBKR. IBKR-specific code remains only where IBKR files are read (import formats), and for trades and IBKR FX rates.
4. **IBKR imports.** Both existing IBKR portfolio import formats (Flex Query and Activity Statement) store their holdings with platform `IBKR`. Uploading, preview and confirm are unchanged.
5. **Existing data.** Portfolio imports stored before this item load without manual migration, as platform `IBKR`. Their files are not changed, renamed or deleted, and their import ids stay valid in URLs.
6. **Platform column.** The Platform column on the Portfolio page shows the holding's platform, not a fixed text.
7. **No other visible change.** With IBKR data only, the Portfolio page shows the same rows, order, CHF values, subtotals, grand total, import selector, sort, filter and stale-data warning as before.

## Acceptance criteria

- [ ] A holding without a platform, or with a blank one, is rejected (R1).
- [ ] Listing portfolio imports gives the platform of each (R2).
- [ ] After importing a Flex Query file and an Activity Statement file, the stored holdings have platform `IBKR` (R4).
- [ ] Pre-existing portfolio files, both with a bare date and with a date plus import timestamp in the name, load as `IBKR` and can be selected by their existing import id; the files are unchanged afterwards (R5).
- [ ] The Platform column shows a holding's platform; a test with a platform other than `IBKR` shows that name (R6).
- [ ] The existing portfolio unit, web and E2E tests pass with their expected values unchanged (R7).

## Out of scope

- Importing the platform-neutral CSV (B-43).
- Showing several platforms together, platform filter, per-platform subtotal, date and warning, and the "IBKR Holdings" section title (B-44).
- The UBS adapter (B-45).
- Any change to the grand total (B-46).
- Trades, realised P&L and the FX rate store.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`.
