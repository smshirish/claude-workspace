# Work Item: 013 - Portfolio — MVP consolidated portfolio view

**Status:** `In Progress`  
**Created:** 2026-12-05  
**Issue:** #13  
**Title:** Portfolio — MVP consolidated portfolio view

## 1. Objective

A new Portfolio screen shows a consolidated view of the user's finances: the latest snapshot of every account (from existing as-of-date snapshots) combined with the latest uploaded IBKR Activity Flex Query report. The screen shows holdings, unrealised PnL, realised PnL, and a CHF grand total. A file-upload control on the same screen accepts new IBKR Flex Query CSV exports.

## 2. Context & Background

### Questions asked

- What accounts are included? → Every account (all account types), not only bank accounts. Each account uses its latest snapshot.
- What if an account has no snapshot yet? → It is excluded from the view (same empty-state behaviour as the Accounts screen).
- Is the IBKR upload required to show the Accounts section? → No. Accounts and IBKR are independent sections. Each section shows an empty state if its data is absent.
- What is the as-of date for IBKR? → The Report Date field in the Open Positions section of the Flex Query CSV.
- Are IBKR snapshots versioned like accounts? → Yes. One snapshot per Report Date. Re-uploading the same Report Date overwrites the existing snapshot for that date. The Portfolio view always uses the latest.
- Where does the FX config file live? → `~/.finance-app/data/fx-rates.json`. Format is a flat JSON object: currency code → CHF rate.
- What is the base currency? → CHF. All section totals and the grand total are in CHF.
- What is the exact IBKR Flex Query CSV structure? → Open item; to be confirmed from a sample export (see handoff).

## Requirements

1. **Navigation**: A "Portfolio" link is added to the shared navigation bar and routes to `GET /portfolio`.

2. **Portfolio screen — Accounts section**: The screen shows each account's latest snapshot as a row: bank name, account number, account type, as-of date, native-currency balance, and CHF-equivalent balance. The section shows a subtotal in CHF. If no account snapshots exist, the section shows an empty-state message.

3. **Portfolio screen — IBKR Holdings section**: The screen shows each open position from the latest IBKR snapshot as a row: symbol, description, asset class, currency, quantity, cost basis, mark price, position value, unrealised PnL (native currency), unrealised PnL in CHF, and report date. The section shows a subtotal of position value in CHF. If no IBKR snapshot has been uploaded, the section shows an empty-state message.

4. **Portfolio screen — Realised PnL section**: The screen shows each trade's realised PnL from the Trades section of the latest IBKR snapshot: symbol, date/time, quantity, trade price, proceeds, commission, realised PnL (native currency), and realised PnL in CHF. The section shows a subtotal of realised PnL in CHF. If no IBKR snapshot exists, the section shows an empty-state message.

5. **Portfolio screen — Grand total**: A grand total row sums Accounts subtotal + IBKR Holdings subtotal + Realised PnL subtotal in CHF.

6. **As-of date per row**: Every data row (account balance, IBKR position, IBKR trade) displays its own as-of date so the user can see when each figure was last updated.

7. **FX conversion**: All CHF-equivalent values are computed by multiplying the native-currency amount by the rate from `fx-rates.json`. The base currency (CHF) rows use a rate of 1 and do not need marking.

8. **Missing FX rate**: If a row's currency has no entry in `fx-rates.json`, the application uses a fallback rate of 1 and visibly marks that row in the UI (e.g. a warning icon or CSS class) so the user knows the CHF value is an approximation.

9. **FX config file**: `~/.finance-app/data/fx-rates.json` stores a flat JSON object: `{ "USD": 0.90, "EUR": 1.05 }`. The file is read at request time (no caching required for MVP). If the file does not exist, all non-CHF rows use the fallback rate.

10. **IBKR upload**: The Portfolio screen includes a file-upload form. On submission (`POST /portfolio/upload`), the application parses the uploaded IBKR Activity Flex Query CSV, extracts the Open Positions and Trades sections, derives the report date from the Open Positions Report Date field, and stores the snapshot.

11. **IBKR snapshot storage**: Snapshots are stored keyed by report date (`~/.finance-app/data/ibkr-positions-YYYY-MM-DD.csv` and `~/.finance-app/data/ibkr-trades-YYYY-MM-DD.csv`). Re-uploading a file whose Report Date matches an existing snapshot overwrites that snapshot. Older snapshots are retained; the Portfolio view always uses the latest report date.

12. **IBKR CSV validation — schema**: If the uploaded file is missing required columns or required sections (Open Positions or Trades), the upload is rejected with structured validation errors matching the behaviour of the existing Accounts CSV import (a user-visible error list, no partial save).

13. **IBKR CSV validation — rows**: Individual row errors (unparseable numbers, missing required field) are collected and returned as row-level errors. The file is rejected if any row errors exist.

14. **Empty state**: Each section independently shows an empty-state message if its data source has no data, mirroring the existing Accounts screen behaviour.

## 3. Acceptance Criteria

- [ ] Navigation bar shows a "Portfolio" link that is active when on `/portfolio`.
- [ ] Accounts section lists every account that has at least one snapshot, one row per account (latest snapshot only).
- [ ] Each account row shows: bank name, account number, account type, as-of date, native balance with currency, CHF balance.
- [ ] IBKR Holdings section lists rows from the latest uploaded IBKR snapshot's Open Positions data.
- [ ] Each IBKR Holdings row shows: symbol, description, asset class, currency, quantity, cost basis, mark price, position value, unrealised PnL (native), unrealised PnL (CHF), report date.
- [ ] Realised PnL section lists rows from the latest uploaded IBKR snapshot's Trades data.
- [ ] Each Realised PnL row shows: symbol, date/time, quantity, trade price, proceeds, commission, realised PnL (native), realised PnL (CHF).
- [ ] Section subtotals (CHF) appear below each section.
- [ ] Grand total row sums all section subtotals in CHF.
- [ ] A row whose currency is absent from `fx-rates.json` shows CHF value = native value and is visually marked.
- [ ] A valid IBKR CSV upload is accepted; on success the page reloads with the new snapshot visible.
- [ ] An invalid IBKR CSV upload (bad schema, missing section, row errors) is rejected with a user-visible error list; no data is stored.
- [ ] Re-uploading an IBKR CSV with the same Report Date overwrites the existing snapshot for that date.
- [ ] With no account snapshots and no IBKR snapshot, all three sections show the empty-state message.

## 4. Constraints & Out of Scope

- Asset allocation breakdowns and charts
- Performance metrics (Sharpe ratio, max drawdown, etc.)
- Live price fetching
- Editing the FX rate config from the UI
- Multi-currency grand total (grand total is CHF only)

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

## Original request

*Feature Request: Portfolio*

MVP of portfolio feature

### What it does

An MVP consolidated portfolio view. It combines the latest snapshot of every account with the latest uploaded Interactive Brokers (IBKR) positions snapshot, and shows holdings, unrealised PnL, realised PnL and a grand total in CHF. Older snapshots are not added in: only the latest snapshot per account and the latest IBKR upload count.

### User trigger

1. Navigation: a new "Portfolio" item in the shared navigation menu opens the Portfolio screen.
2. Upload: on the Portfolio screen, the user uploads an IBKR Activity Flex Query CSV (Open Positions + Trades sections).
3. Account data is not uploaded here. It comes from the existing Accounts snapshots (Feature 2.7), using the latest snapshot for each account.

### Happy path

- The Portfolio screen shows separate sections, plus a grand total:
  - **Accounts**: each account's latest snapshot (each account may have a different as-of date). Applies to every account, not only bank accounts.
  - **IBKR Holdings**: positions from the latest IBKR upload, showing symbol, quantity, cost, current value and unrealised PnL.
  - **Realised PnL**: realised PnL derived from the Trades section of the latest IBKR upload.
  - **Grand total**: the sum across the sections, in CHF.
- Every row shows its own as-of date. This is especially important for account balances, because each account's latest snapshot can have a different date.
- Every row shows its account/transaction currency amount and the converted amount in the base currency, CHF.
- All totals (section totals and the grand total) are in CHF.
- CHF FX rates for all needed currencies are read from a separate config file.

### Failure / edge cases

- Invalid upload (not a valid Flex Query CSV, missing required columns or sections): same behaviour as the existing Accounts CSV import (structured validation errors, file rejected).
- No data yet (no IBKR upload and/or no account snapshots): same empty-state behaviour as the existing Accounts screen.
- Currency with no configured FX rate: use an FX rate of 1 **and visibly mark that row in the UI** as using the fallback rate.

### Out of scope

- Asset allocation breakdowns and charts
- Performance metrics (Sharpe ratio, max drawdown, etc.)
- Live price fetching (values come only from the uploaded report)
- Editing the FX rate config from the UI

### Dependencies

- Feature 2.7 As Of Date versioning (implemented): provides the per-account snapshots and as-of dates.

### Flex Query setup (for the user)

1. In the IBKR Client Portal, go to **Performance & Reports → Flex Queries** and create an **Activity Flex Query**.
2. **Open Positions** section (holdings + unrealised PnL): Symbol, Description, Asset Class, Currency, Quantity, Cost Basis, Mark Price, Position Value, FIFO Unrealized P&L, Report Date.
3. **Trades** section (realised PnL): Symbol, Date/Time, Quantity, Trade Price, Proceeds, Commission, FIFO Realized P&L.
4. Delivery: format **CSV**, headers included; period e.g. **Year to Date**.

Note: field names may differ slightly in the IBKR screen.

### Open items

- [NEEDS CLARIFICATION] Exact Flex Query CSV columns and layout (multi-section CSV structure, header names) are to be confirmed from a sample export the user will provide.
- FX config file lives under the data directory (`~/.finance-app/data/`). File format is left to the design.
- The IBKR snapshot's as-of date is the Flex Query Report Date.
- IBKR uploads are kept as dated snapshots (one per Report Date), like Accounts. Re-uploading a report with the same Report Date behaves the same as Accounts. Older snapshots are kept; the Portfolio view uses the latest.
