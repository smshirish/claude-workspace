# Request

**Issue:** #19
**Title:** Accounts total row styling and test id

## Original idea

Backlog rows B-3 and B-4 in `docs/backlog.md`, done as one item at the user's request:

- B-3: "Total row visual styling on Accounts (bold, distinct colour, total icon)"
- B-4: "`data-testid` on the Accounts total label cell"

## Why

- The Total row in the Accounts table (`accounts.html`, `<tfoot>`) looks like any other row, so the total is easy to miss.
- The "Total" label cell has no `data-testid`, so E2E tests cannot target it.

## Rough scope

- Accounts page only (`accounts.html`, `static/css/style.css`); no backend change.
- Total row: bold text, a distinct colour, and a total icon.
- `data-testid` on the total row and on the label cell.
- E2E check and updated Accounts screenshot.

## Open questions

1. Icon: an inline character (e.g. Σ), an inline SVG, or a CSS pseudo-element?
2. Colour: which colour, and is it a background, text colour or top border?
3. Apply the same style to the Portfolio subtotal and grand-total rows, or Accounts only?
4. `data-testid` names: e.g. `accounts-total-row` and `accounts-total-label`?
