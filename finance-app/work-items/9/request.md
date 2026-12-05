# Request

**Issue:** #9 — Update portfolio view

## Request

Update the portfolio view as follows:

A. On the header / summary area: show the base currency (CHF) and the FX rate used.

B. Position table: instead of showing only IBKR holdings, add a column that mentions the platform (e.g. IBKR or other). Also add an FX rate column.

C. Realized P&L should also have an FX rate column.

D. Grand total section should show:
   - A total of account holdings
   - A subtotal of positions per platform
   - In the end, all amounts summed up
   - The portfolio table should also show summed-up values for both P&L columns

## Why

The current portfolio view does not clearly show base currency, FX rates, multi-platform positions, or proper grand totals / subtotals.

## Scope

- Update the portfolio view UI and related calculations/display.
- Design only for now (follow work-items process). Implementation after design is approved.

## Success looks like

- Base currency and FX rate visible in the summary/header.
- Position table has platform column and FX rate column.
- Realized P&L has FX rate column.
- Grand totals and per-platform subtotals are clear, and P&L columns show summed values.
