# Feature Request: Portfolio

**Issue:** #13 — MVP of portfolio feature

## What it does
An MVP consolidated portfolio view. It combines the latest snapshot of every account with the latest uploaded Interactive Brokers (IBKR) positions snapshot, and shows holdings, unrealised PnL, realised PnL and a grand total in CHF. Older snapshots are not added in: only the latest snapshot per account and the latest IBKR upload count.

## User trigger
1. Navigation: a new "Portfolio" item in the shared navigation menu opens the Portfolio screen.
2. Upload: on the Portfolio screen, the user uploads an IBKR Activity Flex Query CSV (Open Positions + Trades sections).
3. Account data is not uploaded here. It comes from the existing Accounts snapshots (Feature 2.7), using the latest snapshot for each account.

## Happy path
- The Portfolio screen shows separate sections, plus a grand total:
  - **Accounts**: each account's latest snapshot (each account may have a different as-of date). Applies to every account, not only bank accounts.
  - **IBKR Holdings**: positions from the latest IBKR upload, showing symbol, quantity, cost, current value and unrealised PnL.
  - **Realised PnL**: realised PnL derived from the Trades section of the latest IBKR upload.
  - **Grand total**: the sum across the sections, in CHF.
- Every row shows its own as-of date. This is especially important for account balances, because each account's latest snapshot can have a different date.
- Every row shows its account/transaction currency amount and the converted amount in the base currency, CHF.
- All totals (section totals and the grand total) are in CHF.
- CHF FX rates for all needed currencies are read from a separate config file.

## Failure / edge cases
- Invalid upload (not a valid Flex Query CSV, missing required columns or sections): same behaviour as the existing Accounts CSV import (structured validation errors, file rejected).
- No data yet (no IBKR upload and/or no account snapshots): same empty-state behaviour as the existing Accounts screen.
- Currency with no configured FX rate: use an FX rate of 1 **and visibly mark that row in the UI** as using the fallback rate.

## Out of scope
- Asset allocation breakdowns and charts
- Performance metrics (Sharpe ratio, max drawdown, etc.)
- Live price fetching (values come only from the uploaded report)
- Editing the FX rate config from the UI

## Dependencies
- Feature 2.7 As Of Date versioning (implemented): provides the per-account snapshots and as-of dates.

## Flex Query setup (for the user)
1. In the IBKR Client Portal, go to **Performance & Reports → Flex Queries** and create an **Activity Flex Query**.
2. **Open Positions** section (holdings + unrealised PnL): Symbol, Description, Asset Class, Currency, Quantity, Cost Basis, Mark Price, Position Value, FIFO Unrealized P&L, Report Date.
3. **Trades** section (realised PnL): Symbol, Date/Time, Quantity, Trade Price, Proceeds, Commission, FIFO Realized P&L.
4. Delivery: format **CSV**, headers included; period e.g. **Year to Date**.

Note: field names may differ slightly in the IBKR screen.

## Open items
- [NEEDS CLARIFICATION] Exact Flex Query CSV columns and layout (multi-section CSV structure, header names) are to be confirmed from a sample export the user will provide.
- FX config file lives under the data directory (`~/.finance-app/data/`). File format is left to the design.
- The IBKR snapshot's as-of date is the Flex Query Report Date.
- IBKR uploads are kept as dated snapshots (one per Report Date), like Accounts. Re-uploading a report with the same Report Date behaves the same as Accounts. Older snapshots are kept; the Portfolio view uses the latest.
