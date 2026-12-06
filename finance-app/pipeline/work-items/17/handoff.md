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
- [x] Verification (design "Test approach" 1–6)
- [ ] Done

## Open items

- Confirm defaults: `code-review.md` stays in `docs/work-items/<id>/`; the rest of `pipeline/` is unchanged.
- ADR candidate (docs/pipeline split): currently documented in `docs/work-items.md` only — human decides.
- Branch is based on `feature/16-doc-restructure`: merge #16 first.

## What's done

- Orchestrator, wall tests, `.gitignore` (9f746f2).
- `git mv` of #8, #13, #16 artifacts; #13 json files moved on disk (e1708f4).
- Docs, rules, templates point to `pipeline/work-items/<id>/` (3d02798).
- Verification 2026-12-06, all pass:
  1. No artifacts left under `docs/work-items/`.
  2. `git log --follow pipeline/work-items/13/handoff.md`: 12 commits, history kept.
  3. Reference grep: 0 hits outside accepted exceptions.
  4. `result.json` ignored, `handoff.md` tracked.
  5. `test-walls.sh`: 61 passed, 0 failed.
  6. Throwaway worktree, fake `claude`: (a) spec stage committed only `docs/` + `pipeline/work-items/99/` files;
     (b) foreign `pipeline/work-items/98/handoff.md` → pre-flight exit 4; (c) foreign staged file → OUT OF SCOPE, exit 2, nothing committed.

## Accepted grep exceptions

- `docs/work-items/16/` and `17/` records describe the move.
- Gitignored `pipeline/.last_*` logs and appended `## Pipeline log` lines are history.

## What's failing / blocked

- None
