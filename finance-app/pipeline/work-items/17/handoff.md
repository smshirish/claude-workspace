# Handoff

**Issue:** #17  
**Feature:** Move pipeline artifacts to `pipeline/work-items/<id>/`  
**Last updated:** 2026-12-06

## Status

- [x] Request
- [x] Requirements
- [ ] Requirements review (skipped — interactive item)
- [x] Design
- [x] Design review
- [x] Implementation
- [ ] Verification (design "Test approach" 1–6)
- [ ] Done

## Open items

- Confirm defaults: `code-review.md` stays in `docs/work-items/<id>/`; the rest of `pipeline/` is unchanged.
- ADR candidate (docs/pipeline split): currently documented in `docs/work-items.md` only — human decides.
- Branch is based on `feature/16-doc-restructure`: merge #16 first.

## What's done

- Orchestrator, wall tests, `.gitignore` (9f746f2).
- `git mv` of #8, #13, #16 artifacts; #13 json files moved on disk (e1708f4).
- Docs, rules, templates point to `pipeline/work-items/<id>/`.

## Accepted grep exceptions

- `docs/work-items/16/` and `17/` records describe the move.
- Gitignored `pipeline/.last_*` logs and appended `## Pipeline log` lines are history.

## What's failing / blocked

- None
