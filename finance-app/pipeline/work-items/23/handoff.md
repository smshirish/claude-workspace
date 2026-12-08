# Handoff

**Issue:** #23  
**Feature:** Pipeline keeps features.md and backlog status up to date  
**Last updated:** 2026-12-08

## Status

- [x] Request
- [x] Requirements
- [x] Requirements review
- [ ] Design
- [ ] Design review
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

- Design (`docs/work-items/23/design.md`): features script name and CLI; where the two calls go in `orchestrate.sh` (`start_publish` adds backlog.md + features.md to the start commit; before the final `commit_stage` for done); pre-flight backlog-row check; test approach for AC 5–6 without paid agent runs (no orchestrator test harness exists; `claude -p` is called at line ~322).
- Then design review, implementation, verification, merge into claude-101.
