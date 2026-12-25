# Request

**Issue:** #34  
**Title:** Imported-at date on all imports, and switching views to an earlier import

## Original idea

User request (2026-12-25): "Are imported snapshots kept as records and can the portfolio view switch to an earlier date snapshot? Add an imported on field to all imports and allow the view to switch to imported at. Allow the same filter to switch to imported at on the account screen as well."

## Today (from the code)

- Accounts: one file per as-of date (`accounts_<asOfDate>.csv`). Each row already has `importedAt`, but it is not shown. The Accounts screen has an "As of" selector (`asOfDate` parameter, `snapshot-date-select`).
- Portfolio: one positions file and one trades file per report date (`ibkr-positions-<date>.csv`, `ibkr-trades-<date>.csv`), with no imported-at. The Portfolio view always shows the latest report date (`IbkrSnapshotRepository.findLatest`); there is no selector.
- Re-importing the same as-of or report date overwrites the earlier import, so that record is lost.
- Trades and IBKR FX rates are merged into one store each, not kept per import.

## Acceptance criteria

- Every confirmed import (accounts, portfolio, trades) records the date and time it was imported.
- Every accounts import and every portfolio import is kept as its own record. Importing the same as-of or report date again does not overwrite the earlier import.
- The Portfolio view has a selector listing the portfolio imports, newest first, each showing its imported-at date and time and its report date. Choosing one shows the IBKR holdings of that import.
- The Accounts screen's existing selector works the same way: it lists the accounts imports by imported-at date and time, each with its as-of date. Choosing one shows the accounts of that import.
- With nothing chosen, both screens show the same data as today: the latest as-of or report date and, when that date was imported more than once, its most recent import.
- Both screens show the imported-at date and time of the data on display.
- Sorting and filtering keep the chosen import, and choosing another import keeps the active sort and filter.
- Snapshots stored before this feature stay readable and selectable, without manual migration. If their imported-at is unknown, the selector says so rather than inventing a date.
- An unknown or invalid import in the URL falls back to the default, without an error page.

## Notes

Suggested defaults for points the request leaves open; challenge them in the requirements review:

- Realised P&L keeps showing the merged trade list, whichever import is chosen.
- An earlier import is converted to CHF with the currently stored FX rates; rates are not versioned per import.
- The Accounts table inside the Portfolio view keeps showing the latest balance per account; the selector there applies to IBKR holdings only.
- The stale-data warning (B-37) is about the latest report. When the user deliberately chooses an earlier import it should not claim that the latest report is old.

Out of scope: deleting imports, comparing two imports, editing the imported-at date.
