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

## Addendum: merge step (2026-12-08)

**Verdict:** APPROVE with changes (applied to `design.md`)

1. **Temporary worktree instead of checking out `claude-101`:** the first draft switched branches in the caller's tree. That rewrites `orchestrate.sh` under the running process when the feature changes it (as this one does) and leaves the caller on `claude-101` if anything fails. The merge now happens in a `git worktree` removed on exit.
2. **`merge` as a stage, not post-loop code:** gives resume (`completed=e2e` → next stage `merge`), `--from merge` and `--stage merge` for free, and replaces the manual-commands hint for a failed done-status update.
3. **Fetch with `claude-101:claude-101`:** fast-forwards local `claude-101` without a checkout and refuses a diverged branch, replacing a separate ancestry check.

Checked, no change:
- **FR-8/FR-9 and AC 8–10** map to the script steps and test step 8.
- **Idempotency:** the ancestor check skips the merge; status scripts and `commit_stage` already no-op on a re-run.
- **Agent deny rules** (`git merge*`, `git push*`) unchanged: only the orchestrator process runs the script.
- **No ADR:** this reverses the "no automatic merge" default in `docs/agentic-workflow.md` §4/§7, which is updated in place; the decision and its reason are recorded in the requirements review.

## Addendum: merge-step progress (2026-12-08)

**Verdict:** APPROVE with changes (applied to `design.md`)

1. **Script reports its own steps:** the orchestrator cannot see inside `merge_branch.sh`. The first draft set the state to `merge` only before calling it, so a rejected push and a conflict looked the same. The script now prints `step:` lines (opt-in with `MERGE_STEPS=1`, so manual output is unchanged), read as they arrive.
2. **Exit code through the read loop:** reading the output in a `while read` loses the script's exit status; it is passed as a final `rc:` line instead of relying on `PIPESTATUS` in a process substitution.
3. **Testing intermediate states:** the end state alone cannot show order. `WORKFLOW_STATE_LOG` records each write; it is off by default.

Checked, no change:
- **Resume** still keys on `completed`/`status`; `step` is display only.
- **`bin/status.sh`** reads committed handoff files, not the gitignored state; unchanged.
