# Design

**Issue:** #19
**Requirements:** `requirements.md`

## Overview

The changes are CSS, template and test only. There is no Java change.

- The Accounts table styles are renamed to two generic classes, `.table-card` (the wrapper) and `.data-table` (the table). Every data table uses them.
- One more class, `.total-row`, styles total and subtotal rows.
- The Accounts and Portfolio templates use these classes, and the total labels get a `Σ` icon.
- E2E tests are added to the existing spec files, and one new screenshot capture function is added.

## Components

### 1. `static/css/style.css` — shared table style (requirements 1–2, 14, 17)

Replace the `.accounts-table*` block (lines 247–303) with the rules below. Values are unchanged unless marked.

| Selector | From | Rules |
|---|---|---|
| `.table-card` | `.accounts-table-wrapper` | white background, `border-radius: 10px`, shadow; **changed:** `overflow-x: auto` (was `hidden`), so the 11-column holdings table scrolls instead of being clipped. It still clips to the rounded corners. **New:** `margin-bottom: 1.5rem`, to space the stacked Portfolio sections. |
| `.data-table` | `.accounts-table` | `width: 100%`, `border-collapse: collapse`, `font-size: 0.9rem` |
| `.data-table thead th` | `.accounts-table thead` + `thead th` | **Changed:** background `#2b6cb0` and colour `#fff` move from `thead` onto `th`, so the cell's computed background is the header blue (requirement 11). Padding, uppercase and letter spacing are unchanged. |
| `.data-table tbody tr`, `:last-child`, `:hover`, `:nth-child(even)`, `:nth-child(even):hover` | same under `.accounts-table` | unchanged |
| `.data-table td` | `.accounts-table td` | unchanged |
| `.data-table td:first-child` | `.accounts-table td:first-child` | unchanged. The bold first column now also applies to Portfolio (Bank, Symbol), which gives the same look (requirement 15). |
| `.data-table tr.total-row td` | new | `font-weight: 700`, `background: #ebf4ff`, `color: #2c5282`, `border-top: 2px solid #2b6cb0` |

**Specificity (requirement 2).**
- `.data-table tr.total-row td` has specificity (0,2,2).
- It beats `.data-table td:first-child` at (0,2,1) and `.balance-cell` at (0,1,0), so the label and the balance take the total colour and weight.
- `.balance-cell` keeps `font-family`, because the total rule does not set it.
- `.data-table tbody tr:hover` and the zebra rules match `tbody` rows only, so they never override a `tfoot` total row. The Grand Total table has no `tbody` in the source, but browsers add one implicitly, so its row *is* in a `tbody`. The total rule is on `td`, while hover and zebra set the background on `tr`, so the `td` background still wins.

**Why `background` goes on `td` and not `tr`.**
- Zebra and hover apply to `tbody` rows only, so they never reach a `tfoot` total row.
- A background on `td` is what `getComputedStyle` reports for the cell (requirements 10–11).

`.balance-cell` is unchanged. It is the only Accounts-specific column rule (requirement 17).

### 2. `templates/accounts.html` (requirements 3–6, 15)

- Line 70: wrapper `class="accounts-table-wrapper"` → `class="table-card"`. The `th:unless` is unchanged (requirement 6).
- Line 71: `class="accounts-table"` → `class="data-table"`. The `data-testid="accounts-table"` is unchanged.
- `<tfoot>` row:
  ```html
  <tr class="total-row" data-testid="accounts-total-row">
      <td colspan="3" data-testid="accounts-total-label"><span aria-hidden="true">Σ</span> Total</td>
      <td class="balance-cell" th:text="${totalBalance}" data-testid="accounts-total-balance"></td>
  ```

### 3. `templates/portfolio.html` (requirements 7–9, 15–16)

- **Three data tables** (accounts, holdings, P&L):
  - Wrap each `<table>` in `<div class="table-card" th:unless="…">`, moving the `th:unless` from the table to the wrapper. This is the same pattern as Accounts.
  - Each table gets `class="data-table"`. The `data-testid`s stay on the `<table>`, so the existing "table is not visible when empty" tests still hold, because the table is not rendered at all.
- **Subtotal rows:** add `class="total-row"`. The label becomes `<span aria-hidden="true">Σ</span> Subtotal (CHF)`. The `<strong>` is removed, because `.total-row` provides the bold.
- **Grand Total:**
  - the `<section data-testid="portfolio-grand-total-section">` stays; inside it, `<table>` becomes `<div class="table-card"><table class="data-table">`;
  - the row gets `class="total-row"`;
  - the label becomes `<span aria-hidden="true">Σ</span> Grand Total (CHF)`, without `<strong>`.

  It has no header, so only the card and total styles show (requirement 16).
- Existing `data-testid`s, `th:classappend` `fx-fallback`, and all values are unchanged (requirement 9).
- The new card wrappers carry the `th:unless` but no `data-testid`. `thymeleaf-templates.md` asks for an id on the outermost conditional element, but Accounts already uses this pattern, and the tests target the tables. Adding wrapper ids is left to B-20.

### 4. E2E (requirements 10–12)

Tests are added to the existing spec files, so they reuse each file's fixtures and helpers.

| File | Change |
|---|---|
| `e2e/tests/account-total.spec.ts` | New test E2E-5: `accounts-total-row` is visible, and `accounts-total-label` has the text `Σ Total`. On the label cell, computed `background-color` is `rgb(235, 244, 255)` and `font-weight` is ≥ 600. E2E-3 also asserts that `accounts-total-row` is not visible. |
| `e2e/tests/portfolio.spec.ts` | E2 (accounts only): `portfolio-accounts-subtotal` and `portfolio-grand-total` cells have background `rgb(235, 244, 255)`, and the first `th` of `portfolio-accounts-table` has `rgb(43, 108, 176)`. E3 (full): `portfolio-holdings-subtotal` and `portfolio-pnl-subtotal` cells have the total background. |

A small `cssOf(locator, prop)` helper (`locator.evaluate(el => getComputedStyle(el)[prop])`) is local to each spec. A shared helper file is not worth it for two uses.

### 5. `tools/screenshots/capture.mjs` (requirement 13)

- Add a new function `captureTotalRowStyling(page)` that writes to `G_total_row_styling/`:
  - `01_accounts_total_row.png`: `/accounts`, using the fixture imported in the main block;
  - `02_portfolio_tables.png`: `/portfolio`, with accounts only.
- It is called after `captureFeatureE(page)`. No existing function is changed.

## Data flow / behaviour

- No change. The server renders the same values. Only classes, the label text and the wrapper elements change.

## Test approach

1. `mvn test`: a regression run only; it must stay green.
2. Start the backend with `bin/start.sh`, then run `npx playwright test` from `e2e/` (after `source ../bin/env.sh`). The new tests and all existing tests must pass.
3. `node tools/screenshots/capture.mjs`. The human checks `G_total_row_styling/` and the existing `A_`–`F_` shots by eye, to catch regressions from the class rename.
4. `grep -n "accounts-table" src/main/resources/static/css/style.css` → no hits (requirement 17).

## Risks / open questions

- **Merge conflict with #13 (Portfolio MVP)** in `portfolio.html`. The changes are small and local, and whichever item merges second resolves it.
- **The `.data-table td:first-child` bold applies to Portfolio's first column.** This is accepted as part of "same formatting as Accounts".
- **Observations, outside scope, for B-20 (screen formatting rules):**
  - `fx-fallback` rows have no CSS rule, so the "visually marked" test only checks the class.
  - The Accounts sort links in the header have no link colour rule, so they use the browser's default link colour on the blue header.

## Related ADRs

- [ADR 0001 — Shared table and total-row style](../../adr/0001-shared-table-style.md), Proposed.

## Commit plan

1. CSS and both templates (components 1–3), verified by `mvn test` and a visual check.
2. E2E tests and the capture function (components 4–5), verified by test approach 2–4.
3. Handoff, backlog and the done records.

## Agentic instructions

This item is implemented interactively. It is small and UI-only, and needs visual checks by the human.

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Original intent. Do not modify. |
| `requirements.md` | Single source of truth for what to build. |
| `design.md` | How to build it. Follow components 1–5. |
| ADR 0001 | Convention for every future table. |
