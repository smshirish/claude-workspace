# Requirements

**Issue:** #9  
**Title:** Update portfolio view

## Summary

Update the portfolio view so base currency (CHF) and FX rates are clearly visible, positions show the platform, Realized P&L includes FX rate, and grand totals / per-platform subtotals are clear. Also improve the aesthetics of the Account Table.

## Questions asked

- A. Where should base currency and FX rate appear? → In each row of the positions table (accounts column and positions column).
- B. How should the platform be shown? → Dedicated Platform column, placed as the last column in the positions table.
- C. Where should the Realized P&L FX rate appear? → Per row, same style as the positions table.
- D. How should grand totals be laid out? → Grand total row at the bottom of the table + per-platform subtotal rows.
- E. Account Table aesthetics? → Improve column spacing and default widths based on sample data length. Positions table is fine.

## Requirements

1. **Base currency and FX rate visibility**  
   Show the base currency (CHF) and the FX rate used. The FX rate must appear in each row of the positions table, in both the accounts-related column and the positions column.

2. **Platform column**  
   Add a Platform column to the positions table (values such as IBKR or other platforms). This column must be the last column in the positions table. Also include an FX rate column in the positions table.

3. **Realized P&L FX rate**  
   Add an FX rate column to the Realized P&L section. It must appear per row, using the same style as the positions table.

4. **Grand totals and subtotals**  
   - Show a grand total row at the bottom of the relevant table(s).  
   - Show per-platform subtotal rows.  
   - Sum all amounts.  
   - Show summed values for both P&L columns in the portfolio table.

5. **Account Table aesthetics**  
   Improve the layout of the Account Table: better column spacing and slightly larger default column widths. Use the length of sample data to set appropriate default widths and spacing. Do not change the Positions table aesthetics.

## Acceptance criteria

- [ ] Base currency (CHF) and FX rate are visible.
- [ ] FX rate appears in each row of the positions table (accounts column area and positions column).
- [ ] Positions table has a Platform column that is the last column.
- [ ] Positions table has an FX rate column.
- [ ] Realized P&L has an FX rate column shown per row.
- [ ] Grand total row appears at the bottom.
- [ ] Per-platform subtotal rows are shown.
- [ ] Both P&L columns show summed values.
- [ ] Account Table has improved spacing and default column widths based on sample data.
- [ ] Positions table layout remains unchanged.

## Out of scope

- Changes to the Positions table aesthetics (explicitly stated as looking good).
- Backend calculation changes beyond what is needed to display the new columns and totals.
- New platforms or data sources (only display of existing platform information).

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.
