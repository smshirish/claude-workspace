# Requirements Review (Simplicity Rebuttal)

**Issue:** #32  
**Status:** Closed — approved as-is

## Goal of this review

Challenge the requirements for unnecessary complexity. Prefer the simplest solution that satisfies the real need.

This file is a **record** of the review. It must not duplicate the content of `requirements.md`. After accepted changes are merged into the live document, remove any copied requirement text from here.

## Findings

### Keep
- Configuration and import logic correctly constrain to configured pairs only, with no cross-calculation or inversion.
- Storage semantics (replace only on same/later date) are necessary for the "preserve last rate" requirement and prevent unintended downgrades.
- Portfolio view conversion order (IBKR → `fx-rates.json` → fallback 1) correctly implements the request's intent.
- Acceptance criteria comprehensively cover request scenarios, restarts, and defensive edge cases (unparseable dates, invalid rates, missing columns).
- Out-of-scope section appropriately bounds the work: excludes trades Flex Query, GUI editing, rate history, and Accounts FX Rate column.
- Minor defensive details ("extra trailing columns accepted", "rates not inverted") prevent ambiguity without adding real complexity.

### Simplify / Remove
- None. Requirements are well-scoped to the request.

### Open questions / Clarifications
- None. Requirements are clear and actionable.

## Accepted changes applied to requirements.md

- None. Live document approved as-is.

## Verdict

[x] Approved as-is  
[ ] Approved with simplifications  
[ ] Needs revision
