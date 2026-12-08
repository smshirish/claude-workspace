# Handoff

**Issue:** #23  
**Feature:** Pipeline keeps features.md and backlog status up to date  
**Last updated:** 2026-12-08

## Status

- [x] Request
- [x] Requirements
- [x] Requirements review
- [x] Design
- [x] Design review
- [ ] Implementation
- [ ] Verification
- [ ] Done (merged into claude-101)

## Open items

- None
- GitHub issue #23 to be created (`gh` not authenticated).

## What's done

- Branch `feature/23-features-status` from `claude-101`; B-32 extended (backlog script wiring) and linked to #23 (in-progress).
- Decisions 1–4 recorded in `request.md`; folder naming moved from B-32 to B-22.
- `requirements.md` FR-1..FR-7, acceptance criteria 1–7.
- Requirements review APPROVE with 4 changes applied (`requirements-review.md`).

## Next

- Implementation per `docs/work-items/23/design.md`, in order: `reorder_backlog.py` (position fix, `show`), `features.md` Status column, `features_status.py`, `orchestrate.sh` wiring, `tools/ai/test-status-wiring.sh`.
- Verification: run the test script, `bash -n orchestrate.sh`, `test-walls.sh`. Then merge into claude-101.
