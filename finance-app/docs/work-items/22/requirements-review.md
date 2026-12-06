# Requirements Review (Simplicity Rebuttal)

**Issue:** #22  
**Status:** Closed — approved as-is

## Goal of this review

Challenge the requirements for unnecessary complexity. Prefer the simplest solution that satisfies the real need.

This file is a **record** of the review. It must not duplicate the content of `requirements.md`. After accepted changes are merged into the live document, remove any copied requirement text from here.

## Findings

### Keep (no changes)

All 22 requirements align with the request and add appropriate clarity without scope creep:

- Format detection (reqs 1–4): specific, necessary
- Summary row handling (req 5): explicitly stated in request
- Column mapping (req 6): directly from request's mapping table
- Account type validation (req 7): "unknown type is an error" from request, with allowed values listed
- Single as-of date rule (req 8): explicitly in request
- Anonymisation (reqs 9–13): faithful to `tools/csv-converter` and request's mapping file rules
- Finance App format (req 14): reuses existing validation, as stated in request
- Error handling (reqs 15–16): matches request's error/validation strategy
- Preview display (req 17): real numbers as specified in request
- Confirm & redirect (reqs 18–21): matches request's snapshot and page-link behavior
- Thymeleaf data-testid (req 22): cross-references existing project rule

The "Questions asked" section is good methodology—it shows how spec resolved request ambiguities (e.g., format detection keys, mapping file timing, preview content).

### No simplifications needed

No requirements add unnecessary complexity or duplicate logic. Each is minimal and necessary:

- Req 11 (ANON-NNNN format validation): a correctness constraint, not over-specification
- Req 12 (resolver pattern note): architecture guidance, not over-constraining design
- Req 20 ("cheaply" data-type preselection): a good scope guardrail to prevent over-engineering
- Detailed acceptance criteria: testable checklist, not feature creep

## Verdict

✅ **Approved as-is**

No changes applied. Requirements are well-scoped, clear, and ready for design.
