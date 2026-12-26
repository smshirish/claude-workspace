# Design Review

**Issue:** #19  
**Date:** 2026-12-06

Record only; the live design is `design.md`.

## Alignment with requirements

- Requirements 1–18 are covered by components 1–5 and the test approach.
- Requirement 18 is met by ADR 001, which is extracted with this review.
- The claimed line range in `style.css` is correct: the `.accounts-table*` block is lines 247–303, and `.balance-cell` follows at 305.

## Simplicity

- Three generic classes, renamed from existing ones. No framework, and no CSS variables, because one stylesheet does not need them yet.
- E2E goes into the existing spec files, reusing their fixtures. That is cheaper than a new spec with its own setup.
- A local `cssOf` helper in two files is accepted rather than a shared helper module.

## Correctness / completeness

1. **The Grand Total `data-testid` would have been lost.** The design replaced `<section data-testid="portfolio-grand-total-section">` with a `div`. The section now stays, and the card goes inside it.
2. **Specificity was checked:**
   - `.data-table tr.total-row td` (0,2,2) beats `.data-table td:first-child` (0,2,1) and `.balance-cell` (0,1,0).
   - Hover and zebra set the background on `tr`, while the total rule sets it on `td`, so the total wins even inside the Grand Total table, where the browser adds an implicit `tbody`. Added to component 1.
3. **Header colour move.** Setting `background` and `color` on `th` rather than `thead` gives the same look. `getComputedStyle(th)` now returns the blue, which requirement 11 needs.
4. **Conditional wrappers without `data-testid`** deviate from `thymeleaf-templates.md`. This is accepted because it matches the Accounts precedent and the tables keep their ids. Noted in component 3; to be revisited in B-20.
5. **`Σ` encoding.** Both templates declare `<meta charset="UTF-8">`, and Thymeleaf serves UTF-8, so a literal `Σ` is safe and no entity is needed.
6. **Checked, no change needed:**
   - The existing "table not visible when empty" tests still pass, because the table is not rendered.
   - The `fx-fallback` class is still appended, and the `toHaveClass` test still passes.
   - The capture function runs after `capturePortfolio`, which clears the IBKR files, so "accounts only" holds.

## Observations for B-20 (not in scope)

- `fx-fallback` has no CSS.
- The sort links in the Accounts header have no colour rule.

Both are recorded in the design under "Risks".

## ADR

- Extracted [ADR 001 — Shared table and total-row style](../../../adrs/001-shared-table-style.md), status Proposed, and linked from `design.md`.
- The human accepts it, as the status change to Accepted, at merge.

## Verdict

[ ] Approved  
[x] Approved with changes (finding 1 and notes 2 and 4 applied to `design.md`)  
[ ] Needs revision
