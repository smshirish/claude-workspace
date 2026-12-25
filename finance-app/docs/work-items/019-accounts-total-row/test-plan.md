# Test Plan: 019 - Accounts total row styling and test id

**Status:** `Passed`  
**Linked Plan:** [plan.md](plan.md)

## 1. Automated Tests

1. `mvn test`: a regression run only; it must stay green.
2. Start the backend with `bin/start.sh`, then run `npx playwright test` from `e2e/` (after `source ../bin/env.sh`). The new tests and all existing tests must pass.
3. `node tools/screenshots/capture.mjs`. The human checks `G_total_row_styling/` and the existing `A_`–`F_` shots by eye, to catch regressions from the class rename.
4. `grep -n "accounts-table" src/main/resources/static/css/style.css` → no hits (requirement 17).
