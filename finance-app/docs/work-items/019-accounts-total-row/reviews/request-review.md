# Requirements Review

**Issue:** #19  
**Date:** 2026-12-06

Record only; the live document is `requirements.md`.

## Focus

Simplicity, clarity, testability, and fit with the existing CSS, templates and E2E rules.

## Findings

1. **CSS specificity gap (requirement 2).** `.accounts-table td` and `.accounts-table td:first-child` already set colour and weight, and `.balance-cell` sets a green colour. A plain `.total-row td` rule would lose to them, so the label would stay grey. Requirement 2 now says the class wins, and that `.balance-cell` keeps its monospace font.
2. **Requirement 6 described the behaviour wrongly.** The row is not hidden. The whole table is not rendered (`th:unless` on `#lists.isEmpty(accounts)`). It is reworded, and E2E-3 also checks the new row id.
3. **E2E checked the implementation, not the effect (requirements 10–11).** Asserting the CSS class passes even if the stylesheet is not loaded. The computed `background-color` (plus `font-weight` on Accounts) is now asserted instead.
4. **Portfolio label cells are always bold.** They already use `<strong>`, so a `font-weight` check proves nothing there. Requirement 11 checks the background only.
5. **The screenshot requirement conflicted with `.claude/rules/e2e.md`.** That rule requires a new capture function and forbids editing existing ones. Requirement 13 now adds `captureTotalRowStyling` (`G_total_row_styling`). Screenshots are gitignored, so they are checked by eye and not committed.
6. **Accessibility of `Σ`.** A screen reader would read "sigma Total". Wrapping it in `aria-hidden` costs one span. Accepted into requirements 4 and 8; Playwright `toHaveText` still sees `Σ Total`.
7. **Checked, no change needed:**
   - No unit or E2E test asserts the old "Total", "Subtotal" or "Grand Total" label text, so requirement 12 needs no test edits beyond E2E-3.
   - No backend change; `mvn test` is only a regression run.
   - Scope (Accounts + Portfolio) is the human's decision. `portfolio.html` is also touched by #13, so a small merge conflict is possible; this does not block.

## Closed items

Findings 1–6 are applied to `requirements.md`.

## Open items

None.

## Verdict

[ ] Approved  
[x] Approved with changes (listed above and applied)  
[ ] Needs revision

## Added after review (human)

- Requirements 14–18 add a global table style. Portfolio tables match Accounts, and an ADR records the convention.
- The ADR is extracted at design review, per `docs/adr/README.md`, once the class names are fixed in the design.
- Scope now goes beyond B-3 and B-4. This is accepted by the human and noted in the handoff.
