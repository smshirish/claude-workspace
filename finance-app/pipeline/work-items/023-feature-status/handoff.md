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

## Addendum: merge step (2026-12-08)

- Branch `feature/23-merge-step` from `claude-101`. Request: push and merge the branch as the last step before done, through a separate script the pipeline calls.
- Requirements FR-8/FR-9, AC 8–10; requirements review and design review addenda (APPROVE with changes, applied).
- New `tools/ai/merge_branch.sh` (temporary worktree, ff-only update of `claude-101`, `--no-ff` merge, idempotent); new `merge` stage in `orchestrate.sh`; CLAUDE.md and `docs/agentic-workflow.md` updated (automatic merge replaces "no automatic merge").
- Verification: `test-status-wiring.sh` PASS, 45 checks (adds conflict → fail at `merge` with origin unchanged, resume without E2E, merge content, re-run no-op). `bash -n` OK; `test-walls.sh` 85 passed, 0 failed.
- Progress in workflow state (FR-10, AC 11): `step` names the merge sub-step in progress (kept on failure), `merge_commit` records the merge once done; `merge_branch.sh` reports steps with `MERGE_STEPS=1`; optional `WORKFLOW_STATE_LOG`. `test-status-wiring.sh` PASS, 48 checks; `test-walls.sh` 85 passed.

## Next

- First part merged into claude-101 (2026-12-08); B-32 set to `done`.
- Merge step: on `feature/23-merge-step`, awaiting merge into claude-101.
- Create GitHub issue #23 once `gh` is authenticated.
