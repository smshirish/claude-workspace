# Features

Features in progress and done. `orchestrate.sh` adds a row (Status `work started`) when a pipeline starts on a backlog `feature` or `bug`, and sets `done` when E2E passes. A person assigns the `#` number (new rows have `—`).
Goal milestones are defined in [roadmap.md](roadmap.md). Features before work items existed have no work item.

| # | Feature | Notes | Goal | Work item | Status |
|---|---|---|---|---|---|
| 1.0 | User login | Spring Security, BCrypt, form-login | — | — | done |
| 1.1 | Shared navigation menu | Dashboard, Accounts, Sign Out; Thymeleaf fragment | — | — | done |
| 2.0 | Bank account listing | Display imported accounts in a table | G-A1 | — | done |
| 2.1 | CSV import | Upload a file to populate the account list | G-A1 | — | done |
| 2.2 | CSV validation | Schema (Tier 1 fail-fast) + row-level (Tier 2 accumulative) with structured error display | G-A1 | — | done |
| 2.3 | Column sorting | Sort by Bank Name, Account Type, or Balance; toggle direction | G-A1 | — | done |
| 2.4 | Filter bar | Partial case-insensitive filter on Bank Name, Account Number, Account Type; AND logic; GET-based, preserves sort | G-A1 | — | done |
| 2.5 | Filtered total | Balance sum in `<tfoot>`, reflects the active filter; row hidden with the table in the empty state | G-A1 | — | done |
| 2.6 | As Of Date | Nullable `asOfDate` on `BankAccount`, imported from CSV (ISO `YYYY-MM-DD`, not in the future) and shown as a column; not sortable or filterable; legacy rows read as null | G-A1 | — | done |
| 2.7 | As Of Date versioning | Each import is stored as a snapshot keyed by its `asOfDate` (all rows must share one date; re-importing a date replaces that snapshot); snapshot dropdown on Accounts, selected via `?asOfDate=`; confirmation "Imported N accounts for YYYY-MM-DD" | G-A1 | — | done |
| 2.8 | Shared table style and total row | `.table-card` / `.data-table` / `.total-row` on Accounts and Portfolio (ADR 001); Σ total label with light-blue background and border; `accounts-total-row` / `accounts-total-label` testids | G-A1 | #19 | done |
| — | Remove "Welcome <username>" from the top menu; show the username after the app name (B-30) | | G-A1 | #27 | done |
| — | Portfolio view: FX rate column per row and Platform column last (B-27) | | G-A2 | #29 | done |
| — | Portfolio import: FX rates from the IBKR Flex Query rate section (B-26) | | G-A1 | #32 | done |
| — | Portfolio view: sort, filter and stale-data warning for IBKR holdings (B-37) | Filter changes the holdings subtotal only, not the grand total; money columns sort by CHF value | G-A2 | — | done |
| — | Imported-at date on all imports, and switching views to an earlier import | | G-A1, G-A2 | #34 | done |
| — | Holdings carry their platform: stored holdings are platform-neutral, IBKR files unchanged (B-42) | | G-A2 | #35 | done |
