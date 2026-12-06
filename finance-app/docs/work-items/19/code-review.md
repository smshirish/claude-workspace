# Code Review

**Issue:** #19  
**Reviewed:** 2026-12-06  
**Reviewer:** Claude Opus 5.5 (interactive self-review against `requirements.md`, `design.md`, ADR 0001)  
**Verdict:** APPROVE

## Scope

`style.css`, `accounts.html`, `portfolio.html`, `account-total.spec.ts`, `portfolio.spec.ts`, `capture.mjs`. No Java change, so no unit tests (design "Test approach").

## Findings

- No `.accounts-table*` class is left in templates or CSS; E2E selectors use `data-testid` only.
- `.data-table tr.total-row td` (0,2,2) overrides `td:first-child` and `.balance-cell`, so the font stays monospace (req 1–2). E2E computed-style checks confirm it on all five total rows.
- `overflow-x: auto` on `.table-card` still clips the rounded corners, because `overflow-y` then computes to `auto`.
- Every testid is kept, including `portfolio-grand-total-section`, as the design review required.
- A new capture function was added; the existing ones are unchanged (`e2e.md`).

## Notes (no change requested; for B-20)

- The Grand Total card has one row and no header, so its amount sits mid-width and is not under the Balance (CHF) column.
- `fx-fallback` rows have no CSS; sort links use the browser's default link colour; Date/Time is shown as `2026-11-20T14:00`.
