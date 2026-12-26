# Plan Review: [NNN] - [Feature / Task Name]

**Target Document:** `../plan.md`
**Overall Status:** `Pending` | `Changes Requested` | `Approved`
**Cycle 1:** YYYY-MM-DD ([Reviewer]) | **Cycle 2:** YYYY-MM-DD ([Reviewer])

## Review Findings & Resolution Log

| ID | Category | Finding / Issue | Severity | Cycle 1 Resolution | Cycle 2 Re-Review | Cycle 2 Resolution | Final Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| P-01 | Architecture | [e.g., Direct DB call bypasses service layer] | `Blocker` | [Refactored Step 2 to use UserService] | `Verified` | — | `Resolved` |
| P-02 | Risk | [e.g., Missing rollback step if migration fails] | `Major` | [Added down-migration script in Section 4] | `Incomplete` — [Not idempotent] | [Added `IF EXISTS` guards to rollback] | `Resolved` |
| P-03 | Scope | [e.g., Touching unrelated config file] | `Minor` | [Removed file from Section 2 table] | `Verified` | — | `Resolved` |

## Sign-Off
- [ ] All `Blocker` and `Major` findings have Final Status of `Resolved` or `Accepted Risk`
- [ ] `plan.md` status updated to `Approved`
