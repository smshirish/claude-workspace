# ADR-0007: Screen formatting rules

**Status:** Accepted  
**Date:** 2026-12-08  
**Related work item:** #31

## Context

- Templates print raw values: `BigDecimal` scale varies per row, dates are ISO, and all columns are left-aligned.
- More pages with tables are planned (G-A3 pension, G-A4 allocation views); without a rule each page formats differently.
- ADR-0001 already fixes the table classes (`.data-table`, total rows); it says nothing about cell content.

**Options considered:**
1. Format in each template ad hoc. Rejected: drifts per page.
2. Format in the domain or application layer (pre-formatted strings in view rows). Rejected: mixes presentation into the core and breaks numeric assertions in tests.
3. One set of rules, applied in the web layer (Thymeleaf expressions or a small formatting helper in `infrastructure/adapter/in/web`). Chosen.

## Decision

| Data type | Format | Example | Alignment |
|---|---|---|---|
| Amount (any currency, incl. CHF, totals) | 2 decimals, `'` thousands separator, leading `-` | `12'345.67` | right |
| FX rate | 4 decimals | `0.8812` | right |
| Quantity | as stored | `150` | right |
| Percentage | 2 decimals and `%` | `12.50%` | right |
| Date | `dd.MM.yyyy` | `05.12.2026` | left |
| Date-time | `dd.MM.yyyy HH:mm` | `05.12.2026 14:30` | left |
| Currency | ISO code, upper case | `CHF` | left |
| Text | as is | | left |

- Each page has exactly one `h1.page-title`.
- Tables use `.data-table` (ADR-0001); number columns get a right-align class on both `th` and `td`.
- Formatting happens in the web layer only; domain and application types keep `BigDecimal`, `LocalDate` and `LocalDateTime`.

## Consequences

- Positive: one look across pages; new tables follow a written rule.
- Negative / trade-offs: E2E and controller tests that assert raw values must use the formatted text.
- Neutral: input forms (import) are not affected.
