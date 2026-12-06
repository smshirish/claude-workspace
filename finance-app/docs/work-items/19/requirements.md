# Requirements

**Issue:** #19
**Title:** Accounts total row styling and test id

## Summary

Total and subtotal rows stand out from data rows. They use bold text, a light blue background with a blue top border, and a Σ icon before the label.
The style applies to the Accounts Total row, and to the Portfolio subtotal and Grand Total rows.
The Accounts Total row and its label cell get `data-testid`s so E2E tests can target them (B-4).

## Questions asked

- Icon? → The inline character `Σ`, placed before the label text. No asset or icon library.
- Colour? → Background `#ebf4ff`, a 2px `#2b6cb0` top border, and text `#2c5282`. These are close to the existing blue palette.
- Scope? → Accounts and Portfolio, with one shared CSS class.
- Test ids? → `accounts-total-row` on the Accounts `<tr>`, and `accounts-total-label` on its label cell. The existing ids are unchanged.

## Requirements

### Shared style

1. One CSS class in `static/css/style.css` (e.g. `total-row`) styles a total row:
   - every cell is bold;
   - background `#ebf4ff`;
   - text colour `#2c5282`;
   - a 2px solid `#2b6cb0` top border.
2. The class works in any table on any page. Its selector does not depend on `.accounts-table`.

### Accounts page (`accounts.html`)

3. The `<tfoot>` Total row has the class from requirement 1 and `data-testid="accounts-total-row"`.
4. The label cell has `data-testid="accounts-total-label"`, and its text is `Σ Total`.
5. `data-testid="accounts-total-balance"` and the displayed total value are unchanged.
6. When the Total row is hidden today (no accounts), it stays hidden.

### Portfolio page (`portfolio.html`)

7. These rows have the class from requirement 1:
   - `portfolio-accounts-subtotal`;
   - `portfolio-holdings-subtotal`;
   - `portfolio-pnl-subtotal`;
   - `portfolio-grand-total`.
8. Their label text starts with `Σ `, for example `Σ Subtotal (CHF)` and `Σ Grand Total (CHF)`.
9. Existing `data-testid`s and values are unchanged.

### Tests

10. E2E for Accounts:
    - `accounts-total-row` is visible;
    - `accounts-total-label` has the text `Σ Total`;
    - the row has the CSS class from requirement 1;
    - the computed `font-weight` of the label cell is bold (≥ 600).
11. E2E for Portfolio: each of the four rows in requirement 7 has the class.
12. Existing E2E tests still pass. Any test that asserts the old label text exactly is updated.
13. The Accounts and Portfolio screenshots are recaptured with `tools/screenshots/capture.mjs`.

## Acceptance criteria

- Requirements 1–13 hold.
- `mvn test` passes, and so does `npx playwright test` against the running backend.

## Out of scope

- Backend, model or controller changes.
- An icon library or image assets.
- Styling for other tables or pages.
