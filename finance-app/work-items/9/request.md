# Request

**Issue:** #9 — Update portfolio view

## Request

Update the portfolio view as follows:

A. Show the base currency (CHF) and the FX rate used.  
   **Clarification:** The FX rate (and related info) should appear in each row of the positions table — in the accounts column as well as the positions column.

B. Position table: instead of showing only IBKR holdings, add a column that mentions the platform (e.g. IBKR or other). Also add an FX rate column.  
   **Clarification:** The Platform column should be the last column in the portfolio positions table.

C. Realized P&L should also have an FX rate column.  
   **Clarification:** Same style as the positions table — FX rate appears per row.

D. Grand total section should show:
   - A total of account holdings
   - A subtotal of positions per platform
   - In the end, all amounts summed up
   - The portfolio table should also show summed-up values for both P&L columns  
   **Clarification:** Grand total row at the bottom of the table + per-platform subtotal rows.

## Why

The current portfolio view does not clearly show base currency, FX rates, multi-platform positions, or proper grand totals / subtotals.

## Scope

- Update the portfolio view UI and related calculations/display.
- Design only for now (follow work-items process). Implementation after design is approved.

## Success looks like

- Base currency and FX rate visible (including per-row in accounts and positions columns).
- Position table has platform column (last column) and FX rate column.
- Realized P&L has FX rate column (per row).
- Grand total row at the bottom + per-platform subtotal rows; P&L columns show summed values.

E. Account Table aesthetics:  
   The Account Table is not aesthetically good. Lay out the columns with better spacing and make the columns a bit bigger. Consider the length of sample data to adjust default column widths and spacing.  
   (Positions table looks good — no change needed there.)
