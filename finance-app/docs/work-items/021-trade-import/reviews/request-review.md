# Requirements Review (Simplicity Rebuttal)

**Issue:** #21  
**Status:** Closed — accepted changes applied to requirements.md

## Goal of this review

Challenge the requirements for unnecessary complexity. Prefer the simplest solution that satisfies the real need.

This file is a **record** of the review. It must not duplicate the content of `requirements.md`. After accepted changes are merged into the live document, remove any copied requirement text from here.

## Findings

### Keep
- Requirements 1–13 accurately capture the request: data type selector, detection logic, parsing/mapping, validation, preview/confirm flow, error handling. All necessary, no creep.
- Acceptance criteria are thorough and testable; they match the request specifics (sample file row count, as-of date, FX rate section ignored, error fixtures, Portfolio import unchanged).
- Thymeleaf data-testid convention (requirement 15) is necessary for E2E testing.
- Notes for agents section is a good addition for downstream clarity.

### Simplify / Remove (accepted — now in requirements.md)
- **Requirement 14:** Rewrote to remove the assumption about Portfolio snapshot implementation. The original language "The Portfolio page's Realised P&L **no longer depends** on trades stored in Portfolio snapshots" makes an implementation-detail assumption (that Realised P&L currently reads from Portfolio snapshots) which is flagged as an open item in handoff. The requirement correctly specifies the behaviour (Realised P&L reads from Trades dataset) without assuming how that changes existing code. Simplified to focus on the actual requirement.

### Open questions / Clarifications
- None beyond handoff items #2 and #3 (migration of existing trades, timezone handling).

## Accepted changes applied to requirements.md

- **Requirement 14:** Removed "The Portfolio page's Realised P&L no longer depends on trades stored in Portfolio snapshots." Kept the core requirement: "Realised P&L reads from the Trades dataset, keeping the existing CHF conversion" (which is already stated elsewhere). The assumption about Portfolio snapshot refactoring is a design question (handoff item #2), not a requirement.

## Verdict

- [x] Approved with simplifications (listed above and applied)
