# Request

**Issue:** #31  
**Title:** Screen formatting rules applied to all pages (B-20)

## Original idea

Backlog B-20 (tech-debt): screen formatting rules for page headers, tables, cell formatting by data type (amounts, currencies, percentages, dates) and date format; recorded as a convention (ADR) and applied to existing pages. The rules are in `docs/adr/0007-screen-formatting.md`.

## Acceptance criteria

- Amounts (balances, prices, cost basis, values, P&L, proceeds, commission, CHF amounts, subtotals and totals) show 2 decimals with an apostrophe thousands separator, e.g. `12'345.67` and `-1'234.50`.
- FX rates show 4 decimals, e.g. `0.8812`.
- Quantities show as stored, without trailing zeros beyond the stored scale changing.
- Dates show as `dd.MM.yyyy`, e.g. `05.12.2026`; date-times show as `dd.MM.yyyy HH:mm`.
- Currency codes show as upper-case ISO codes.
- Number columns (amounts, FX rates, quantities) are right-aligned in their header and cells; text and date columns stay left-aligned.
- Every page (Dashboard, Accounts, Portfolio, Import) has exactly one `h1` with class `page-title`.
- The formatting applies to the Accounts, Portfolio and Dashboard tables, including subtotal and total rows.
