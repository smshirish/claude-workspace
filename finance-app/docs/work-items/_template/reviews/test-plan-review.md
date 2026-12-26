# Test Plan Review: [NNN] - [Feature / Task Name]

**Target Document:** `../test-plan.md`
**Overall Status:** `Pending` | `Changes Requested` | `Approved`
**Cycle 1:** YYYY-MM-DD ([Reviewer]) | **Cycle 2:** YYYY-MM-DD ([Reviewer])

## Review Findings & Resolution Log

| ID | Category | Finding / Issue | Severity | Cycle 1 Resolution | Cycle 2 Re-Review | Cycle 2 Resolution | Final Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| T-01 | Coverage | [e.g., No test maps to Acceptance Criteria #3] | `Blocker` | [Added integration test in Section 1] | `Verified` | — | `Resolved` |
| T-02 | Edge Case | [e.g., Boundary condition for max payload missing] | `Major` | [Added test case for >10MB payload] | `Incomplete` — [Missing status assertion] | [Specified 413 status code assertion] | `Resolved` |
| T-03 | Regression | [e.g., Confirm legacy endpoint unaffected] | `Minor` | [Added checklist item in Section 3] | `Verified` | — | `Resolved` |

## Sign-Off
- [ ] Every Acceptance Criterion in `request.md` has a matching test
- [ ] All `Blocker` and `Major` findings have Final Status of `Resolved` or `Accepted Risk`
- [ ] `test-plan.md` status updated to `Approved`
