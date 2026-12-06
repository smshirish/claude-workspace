# Requirements

**Issue:** #19
**Title:** Accounts total row styling and test id

## Summary

Total and subtotal rows stand out from data rows. They use bold text, a light blue background with a blue top border, and a Σ icon before the label.
The style applies to the Accounts Total row, and to the Portfolio subtotal and Grand Total rows.
The Accounts Total row and its label cell get `data-testid`s so E2E tests can target them (B-4).
Every data table in the app uses one shared table style for its header and rows, with the total style on top. Today that means the Accounts table and the Portfolio tables. This is a project-wide convention, recorded as an ADR.

## Questions asked

- Icon? → The inline character `Σ`, placed before the label text. No asset or icon library.
- Colour? → Background `#ebf4ff`, a 2px `#2b6cb0` top border, and text `#2c5282`. These are close to the existing blue palette.
- Scope? → Accounts and Portfolio, with one shared CSS class.
- Test ids? → `accounts-total-row` on the Accounts `<tr>`, and `accounts-total-label` on its label cell. The existing ids are unchanged.
- Added by the human after the requirements review: Portfolio tables get the same formatting as Accounts. This is global: all tables use one row style and one total style, recorded as an ADR.

## Requirements

### Shared style

1. One CSS class in `static/css/style.css` (e.g. `total-row`) styles a total row:
   - every cell is bold;
   - background `#ebf4ff`;
   - text colour `#2c5282`;
   - a 2px solid `#2b6cb0` top border.
2. The class works in any table on any page. Its selector does not depend on `.accounts-table`.
   It takes precedence over existing cell rules for colour and weight, including `.accounts-table td:first-child` and `.balance-cell`.
   `.balance-cell` keeps its monospace font.

### Accounts page (`accounts.html`)

3. The `<tfoot>` Total row has the class from requirement 1 and `data-testid="accounts-total-row"`.
4. The label cell has `data-testid="accounts-total-label"`, and its text is `Σ Total`.
   The `Σ` is wrapped in `<span aria-hidden="true">`, so screen readers read "Total".
5. `data-testid="accounts-total-balance"` and the displayed total value are unchanged.
6. When no account matches, the table is not rendered (`th:unless`), so the Total row is absent. This is unchanged.

### Portfolio page (`portfolio.html`)

7. These rows have the class from requirement 1:
   - `portfolio-accounts-subtotal`;
   - `portfolio-holdings-subtotal`;
   - `portfolio-pnl-subtotal`;
   - `portfolio-grand-total`.
8. Their label text starts with `Σ `, for example `Σ Subtotal (CHF)` and `Σ Grand Total (CHF)`. The `Σ` uses the same `aria-hidden` span as requirement 4.
9. Existing `data-testid`s and values are unchanged.

### Global table style

14. One shared, page-independent table style in `style.css` covers:
    - the card wrapper (white background, rounded corners, shadow);
    - the header (blue `#2b6cb0`, white uppercase text);
    - cell padding;
    - row borders;
    - zebra striping;
    - hover.

    It is the current Accounts look, moved to generic class names.
15. The Accounts table and the three Portfolio data tables (accounts, IBKR holdings, realised P&L) use the style from requirement 14. They look the same, apart from page-specific column rules such as `.balance-cell`.
16. The Portfolio Grand Total table, which has no header, uses the card wrapper and the total-row style from requirement 1.
17. No Accounts-specific table selectors remain in `style.css`, other than column rules that only apply to Accounts.
18. The convention is recorded as an ADR in `docs/adr/` (status Proposed, extracted at design review): all data tables use the shared table style, and all total and subtotal rows use the total-row style. New pages must follow it. The ADR is linked from `design.md` under "Related ADRs".

### Tests

10. E2E for Accounts:
    - `accounts-total-row` is visible;
    - `accounts-total-label` has the text `Σ Total`;
    - the label cell's computed `background-color` is `rgb(235, 244, 255)`;
    - the label cell's computed `font-weight` is bold (≥ 600);
    - with no matching accounts, `accounts-total-row` is absent (extends existing E2E-3).
11. E2E for Portfolio:
    - the rows from requirement 7 that a test fixture renders have the computed `background-color` `rgb(235, 244, 255)`;
    - the header cells of a rendered Portfolio data table have the computed `background-color` `rgb(43, 108, 176)`, the same as Accounts (requirement 15).
12. Existing E2E tests still pass. Any test that asserts the old label text exactly is updated.
13. Add a new `captureTotalRowStyling` function in `tools/screenshots/capture.mjs`, writing to `G_total_row_styling`. It takes two shots:
    - the Accounts table with the Total row;
    - the Portfolio page with the accounts table, its subtotal and the Grand Total, in the shared style.

    Existing capture functions are not changed (`.claude/rules/e2e.md`).

## Acceptance criteria

- Requirements 1–18 hold.
- `mvn test` passes, and so does `npx playwright test` against the running backend.

## Out of scope

- Backend, model or controller changes.
- An icon library or image assets.
- Pages without tables (login, dashboard).
- Column-level formatting changes, such as number alignment or currency fonts on Portfolio.
