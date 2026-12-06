# ADR-0001: Shared table and total-row style

**Status:** Accepted (2026-12-06, merged into claude-101 in 16e283b)  
**Date:** 2026-12-06  
**Related work item:** #19

## Context

- Accounts had its own table classes (`.accounts-table`, `.accounts-table-wrapper`).
- The Portfolio tables had no styling, so the same kind of data looked different on each page.
- Total and subtotal rows looked like data rows.
- More pages with tables are planned (G-A3 pension, G-A4 allocation views). Without a rule, each feature would add its own page-specific table CSS.

**Options considered:**
1. Per-page table classes, which is the status quo.
2. A CSS framework or component library. Rejected because it is too heavy for a few Thymeleaf pages, and adds a dependency.
3. A small set of generic classes in `static/css/style.css`. Chosen.

## Decision

Every data table in the app uses the shared classes in `static/css/style.css`:

- `.table-card` — the wrapper element (white card, rounded corners, shadow, horizontal scroll for wide tables). It carries the empty-state `th:unless`.
- `.data-table` — the `<table>`: a blue header (on `th`), padding, row borders, zebra striping and hover.
- `.total-row` — on every total and subtotal `<tr>`. It gives bold text, a light blue cell background, dark blue text and a blue top border. The label starts with `<span aria-hidden="true">Σ</span>`.

Page-specific CSS is only for single columns (e.g. `.balance-cell`). It is never for whole tables or rows.

## Consequences

- Positive: every table looks the same. A new page gets the look by adding two classes, and totals are recognisable everywhere.
- Negative / trade-offs:
  - A change to `.data-table` affects every page, so screenshots of all table pages must be checked.
  - The first column is bold on every table.
- Neutral: cell formatting by data type (numbers, dates, currencies) is not decided here. That is B-20, which may extend or supersede this ADR.
