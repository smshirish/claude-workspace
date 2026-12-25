# Requirements

**Issue:** #34  
**Title:** Imported-at date on all imports, and switching views to an earlier import

## Summary

Every confirmed import (accounts, portfolio, trades) records when it was imported. Accounts and portfolio imports are kept as separate records instead of overwriting an earlier import of the same as-of or report date. The Portfolio view gains a selector for portfolio imports, and the Accounts screen's existing selector lists accounts imports by imported-at. Both screens show the imported-at of the data on display. Data stored before this feature stays readable.

## Questions asked

- Realised P&L when an earlier import is chosen? → Keeps showing the merged trade list (request default; to challenge in review).
- FX for an earlier import? → Currently stored rates; not versioned per import (request default).
- Accounts table inside the Portfolio view? → Keeps showing the latest balance per account; selector applies to IBKR holdings only (request default).
- Stale-data warning (B-37) on an earlier import? → Must not claim the latest report is old (request default).

## Requirements

1. **Imported-at recorded.** Every confirmed accounts, portfolio and trades import records its date and time of import.
2. **Imports kept.** Each accounts import and each portfolio import is stored as its own record. Re-importing the same as-of or report date does not overwrite or alter an earlier import.
3. **Trades and FX.** Trades and IBKR FX rates remain one merged store each. Trades imports record imported-at, but are not selectable.
4. **Portfolio selector.** The Portfolio view has a selector listing portfolio imports, newest imported-at first. Each entry shows imported-at (date and time) and report date. Choosing one shows the IBKR holdings of that import.
5. **Accounts selector.** The existing Accounts selector lists accounts imports, newest imported-at first, each showing imported-at (date and time) and as-of date. Choosing one shows the accounts of that import.
6. **Default selection.** With nothing chosen, each screen shows the latest as-of or report date and, if that date was imported more than once, its most recent import (same data as today).
7. **Imported-at display.** Both screens show the imported-at date and time of the data on display.
8. **State kept.** Sorting and filtering keep the chosen import; choosing another import keeps the active sort and filter.
9. **Legacy snapshots.** Snapshots stored before this feature remain readable and selectable without manual migration. Where imported-at is unknown, the selector and display say it is unknown; no date is invented. Legacy accounts rows that already hold `importedAt` use it.
10. **Invalid selection.** An unknown or malformed import identifier in the URL falls back to the default view with no error page.
11. **Portfolio side data.** Realised P&L shows the merged trade list whichever import is chosen. An earlier import is converted to CHF with the currently stored FX rates. The Accounts table in the Portfolio view keeps showing the latest balance per account.
12. **Stale warning.** The stale-data warning (B-37) reflects the latest report. When an earlier import is chosen deliberately, the page does not state that the latest report is old.
13. **Ordering of ties.** Imports are ordered by imported-at descending; legacy imports with unknown imported-at sort after known ones, by report/as-of date descending.

## Acceptance criteria

- [ ] After a confirmed accounts, portfolio or trades import, the stored record has an imported-at date and time (R1).
- [ ] Importing the same as-of date twice yields two selectable accounts imports; the first one's data is unchanged (R2).
- [ ] Importing the same report date twice yields two selectable portfolio imports; the first one's holdings are unchanged (R2).
- [ ] Portfolio selector lists imports newest first, each entry showing imported-at date+time and report date; choosing one shows that import's holdings (R4).
- [ ] Accounts selector lists imports newest first, each entry showing imported-at date+time and as-of date; choosing one shows that import's accounts (R5).
- [ ] With no selection, both screens show the latest date's most recent import, identical to pre-feature output when each date was imported once (R6).
- [ ] Both screens display the imported-at of the shown data (R7).
- [ ] Sorting/filtering retains the chosen import; changing the import retains sort and filter (R8).
- [ ] Pre-feature files load and appear in selectors; those without imported-at are labelled unknown and no fabricated date appears (R9).
- [ ] A bogus or malformed import parameter renders the default view with HTTP 200 (R10).
- [ ] With an earlier portfolio import chosen, realised P&L equals the merged-list result, CHF values use current FX, the Accounts table shows latest balances (R11).
- [ ] With an earlier portfolio import chosen, no "latest report is stale" message is shown (R12).
- [ ] Trades import records imported-at and trades remain merged (R1, R3).

## Out of scope

- Deleting imports.
- Comparing two imports.
- Editing the imported-at date.
- Versioning trades or FX rates per import.
- Selector for the Accounts table inside the Portfolio view.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `pipeline/work-items/<id>/handoff.md`. Do not read `requirements-review.md` unless handoff links to it.
