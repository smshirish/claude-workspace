# Design review: #23

**Date:** 2026-12-08 · **Verdict:** APPROVE with changes (applied to `design.md`)

## Changes applied

1. **Recovery when done-status fails:** the design said to re-run `--from e2e`, which repeats a paid E2E run for a failure in a free local script. The `fail_stage` message now gives the two manual commands and a commit instead.

## Checked, no change

- **Requirements coverage:** FR-1 (features.md), FR-2 (`features_status.py`), FR-3 (`reorder_backlog.py status`), FR-4/5 (`set_item_status` in `start_publish` and before the final commit), FR-6 (pre-flight `show --issue`, restore + `fail_stage`), FR-7 (one handoff line per change). AC 2–6 map to test-script steps; AC 7 is manual.
- **`reorder_backlog.py` change:** the position bug fix is needed: without it, `in-progress` moves the row down in priority. `show` is the smallest read-only way for pre-flight to reuse the script's row matching, rather than a separate grep.
- **No partial commit:** start fails before `git commit`; done failure restores both files before `fail_stage`, and `fail_stage` exits before `commit_stage`.
- **Scope check:** `commit_stage` only checks `work-items/` paths; `docs/backlog.md` and `docs/features.md` pass.
- **`--stage` runs** never set `done`: consistent with "pipeline complete" only after a full run.
- **Test isolation:** scratch clone with a scratch bare `origin`; stub `claude` and `mvn` on `PATH`; no paid run, no push to GitHub.

## Considered, not changed

- **Shell-only implementation** (awk/sed in `orchestrate.sh`): rejected. features.md Notes can contain `|`, so parsing from the right needs the same care as the backlog; Python reuses `reorder_backlog.Row`.
- **ADR:** none. Tooling follows existing orchestrator patterns; no new architectural decision.
