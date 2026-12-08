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
- [x] Implementation
- [x] Verification
- [ ] Done (merged into claude-101)

## Open items

- None
- GitHub issue #23 to be created (`gh` not authenticated).

## What's done

- Branch `feature/23-features-status` from `claude-101`; B-32 extended (backlog script wiring) and linked to #23 (in-progress).
- Decisions 1–4 recorded in `request.md`; folder naming moved from B-32 to B-22.
- `requirements.md` FR-1..FR-7, acceptance criteria 1–7.
- Requirements review APPROVE with 4 changes applied (`requirements-review.md`).

## Verification (2026-12-08)

- `tools/ai/test-status-wiring.sh`: PASS, 28 checks (AC 2–6; scratch clone, stub claude/mvn, scratch origin).
- `bash -n orchestrate.sh`: OK. `test-walls.sh`: 85 passed, 0 failed (AC 7).
- Script renamed `reorder_backlog.py` → `backlog.py` (it reorders, adds, sets status and shows rows).
- Found during implementation: `backlog.py status` moved a row that stayed in its table (fixed; position now kept); importing `backlog` wrote `tools/ai/__pycache__`, which `git add -A` would commit (fixed: `sys.dont_write_bytecode`).

## Next

- Merge into claude-101; set B-32 to `done` (`python3 tools/ai/backlog.py status B-32 done`).
- Create GitHub issue #23 once `gh` is authenticated.
