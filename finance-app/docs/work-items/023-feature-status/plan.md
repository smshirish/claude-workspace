# Plan: 023 - Pipeline keeps features.md and backlog status up to date

**Status:** `Done`  
**Linked Request:** [request.md](request.md)  
**Test plan:** [test-plan.md](test-plan.md)

## Overview

A new script, `tools/ai/features_status.py`, keeps `docs/features.md` in step with the work item. `orchestrate.sh` calls it alongside the existing `tools/ai/backlog.py status --issue` from one helper, `set_item_status`. The helper runs at spec start (its output goes into the start commit) and after E2E passes (its output goes into the "pipeline complete" commit). Pre-flight checks that the backlog has exactly one row for the item. A test script runs both paths in a scratch clone, with a stub `claude` on `PATH` so no paid agent runs.

## Components

| Component | Change | Notes |
|---|---|---|
| `docs/features.md` | Status column, last; all rows `done`; title `# Features`; intro text | FR-1 |
| `tools/ai/features_status.py` | **new** | FR-2 |
| `tools/ai/backlog.py` | `status`: keep row position when it stays in the same table; new `show --issue N` | FR-3, FR-6 |
| `.claude/orchestration/orchestrate.sh` | `set_item_status` helper; pre-flight check; calls in `start_publish` and before the final commit | FR-4–FR-7 |
| `tools/ai/merge_branch.sh` | **new** | FR-8 |
| `.claude/orchestration/orchestrate.sh` | new final stage `merge` | FR-9 |
| `tools/ai/test-status-wiring.sh` | **new**, scratch-clone test | AC 2–10 |
| `CLAUDE.md`, `docs/agentic-workflow.md` | say the orchestrator merges into `claude-101` after E2E | FR-9 |

### features.md (FR-1)

Header becomes `| # | Feature | Notes | Goal | Work item | Status |`, and every existing row gets `| done |`. The intro reads:

> Features in progress and done. `orchestrate.sh` adds a row (Status `work started`) when a pipeline starts on a backlog `feature` or `bug`, and sets `done` when E2E passes. A person assigns the `#` number (new rows have `—`).

### features_status.py (FR-2)

```
features_status.py start|done <issue#> [--root DIR]
```

- `--root` is the finance-app directory. The default is `Path(__file__).resolve().parents[2]`. Paths used: `docs/features.md`, `docs/backlog.md` and `docs/work-items/<issue#>/request.md`. The test points `--root` at a scratch copy.
- The backlog lookup imports `load` and `Row` from `backlog` in the same folder (`sys.path` gets the script's folder). It matches `issue == "#<n>"` across the Open and Done rows.
  - 0 or more than 1 match: `exit("…")` with code 1, and no write.
- If the backlog type is not `feature` or `bug`: print `n/a (<type>)` and exit 0, with no write.
- features.md rows are parsed from the right, like the backlog: `Work item` = `cells[-3]` and `Status` = `cells[-2]`. Notes may contain `|`.
  - The table is the run of lines starting with `|` after the `| # |` header and its separator.
  - More than one row with Work item `#<n>`: exit 1, with no write.
  - No row: append `| — | <title> | | <goal> | #<n> | <status> |`. Title comes from the first line of request.md matching `^\*\*Title:\*\*\s*(.+)$`. If there is none, exit 1.
  - One row: replace only its last cell.
- The file is written only if the text changed, which makes the command idempotent. Prints `work started` or `done`, or `unchanged (<status>)` when there was nothing to change.

### backlog.py

- **Bug fix (needed for idempotency):** today `status` removes the row and appends it at the end of its type group, even when it stays in the Open table. Running `in-progress` on an open row therefore moves it down in priority. Fix: when the old and new statuses are on the same side of `CLOSED`, change the row in place. Move it only when it crosses between tables.
- **`show --issue N`:** prints `<ID> <type> <status>` for exactly one match and exits 0. With 0 or more than 1 matches, it exits 1 with the same message as `status`. Pre-flight uses this. It is read-only.

### orchestrate.sh (FR-4 to FR-7)

```bash
BACKLOG_TOOL="tools/ai/backlog.py"; FEATURES_TOOL="tools/ai/features_status.py"
STATUS_FILES=(docs/backlog.md docs/features.md)

# set_item_status in-progress|done : backlog + features; one handoff line; on error restore both files and fail_stage
set_item_status() {
  local b f fs; fs=$([[ $1 == done ]] && echo done || echo start)
  if b=$(python3 "$BACKLOG_TOOL" status --issue "$ITEM" "$1" 2>&1) && f=$(python3 "$FEATURES_TOOL" "$fs" "$ITEM" 2>&1); then
    handoff_log "backlog $b → $1; features: $f"
  else
    git checkout -q -- "${STATUS_FILES[@]}"
    fail_stage "status update ($1) failed: ${f:-$b}"
  fi
}
```

- **Pre-flight (FR-6):**
  - `python3` joins the required-tools list.
  - `python3 "$BACKLOG_TOOL" show --issue "$ITEM"` must succeed; otherwise add an error naming `#$ITEM`. This runs on every start stage, because the done path needs the row too. It exits 4 before any stage runs.
- **Start (FR-4):** in `start_publish`, inside `[[ $START == spec ]]`:
  - Set `CUR_STAGE=spec`, then call `set_item_status in-progress` before `handoff_log "work item started…"`.
  - `git add` and `git commit --` both take `"${STATUS_FILES[@]}"` as well as request and handoff. The push follows as now.
  - `fail_stage` there exits before any commit, so nothing is partly committed.
- **Done (FR-5):** in the `merge` stage (below), first step: `set_item_status done`. The `commit_stage "docs: pipeline complete…"` (`git add -A`) picks up backlog, features and handoff. If the status scripts fail, `fail_stage` marks `merge` failed; re-running resumes at `merge`, which is free (no agent), so no manual commands are needed.
- `--stage <s>` (ONLY) for any stage but `merge` exits inside the loop and never reaches the done path, as today.
- A re-run at `--from spec` calls `in-progress` again, which is idempotent: no diff.
- The scope check in `commit_stage` only looks at `work-items/` paths, so the two docs files pass.

### merge_branch.sh (FR-8)

```
tools/ai/merge_branch.sh <branch> <issue#>
```

Bash, since it is only git calls. Target is `claude-101` (constant). `GIT_TERMINAL_PROMPT=0`, so a push never waits for credentials.

1. `<branch>` must exist locally. If it is the current branch, tracked files must be clean (uncommitted work would not be merged).
2. `git push -q -u origin <branch>`.
3. If `origin` has `claude-101`: `git fetch -q origin claude-101:claude-101`. Git updates the local ref only by fast-forward, so a diverged local `claude-101` fails here with nothing changed. Local `claude-101` must exist afterwards.
4. If `git merge-base --is-ancestor <branch> claude-101`: already merged, skip to 6 (FR-8 idempotency; also the resume path after a failed push in 6).
5. Merge in a temporary worktree: `git worktree add` of `claude-101` in `mktemp -d`, then `git -C $wt merge --no-ff -m "Merge <branch> (#<n>) into claude-101" <branch>`. On conflict: list the conflicted files, `merge --abort`, exit 1. A `trap` on EXIT removes the worktree on every path.
   - Why a worktree: checking out `claude-101` in the caller's tree would swap files under the running `orchestrate.sh` (which itself may differ between the branches), touch untracked pipeline debris, and leave the caller on the wrong branch on failure.
6. `git push -q origin claude-101`. If it fails the merge commit stays local; a re-run skips step 5 and pushes.
7. Print `merged <branch> into claude-101 (<sha>)`, or `already merged …`.

Exit 1 with `merge_branch: <cause>` on stderr for any failure. Pushing `claude-101` also pushes any local `claude-101` commits not yet on origin; that is the integration branch's normal state, so the script does not refuse it.

### orchestrate.sh merge stage (FR-9)

`STAGES` gains `merge` after `e2e`, so `--from merge`, `--stage merge`, the prerequisite check and the resume logic work unchanged. `MERGE_TOOL="tools/ai/merge_branch.sh"`.

```bash
stage_merge() {
  CUR_STAGE="merge"; CUR_ATTEMPT=0
  set_item_status done
  handoff_log "pipeline done on $BRANCH — merging into claude-101"
  commit_stage "docs: pipeline complete for $FEATURE (#$ITEM)"
  local out
  out=$("$MERGE_TOOL" "$BRANCH" "$ITEM" 2>&1) || fail_stage "merge into claude-101 failed: $out
Fix it (e.g. merge claude-101 into $BRANCH and resolve the conflict, then commit), then re-run: $0 $FEATURE --item $ITEM"
  log "$out"
  write_state "done" 0 "done"
}
```

- The post-loop block shrinks to log lines; `write_state done` moves into `stage_merge`, so `--stage merge` also marks done.
- `load_state`: a `done` state now implies `COMPLETED=merge` (was `e2e`).
- `fail_stage` appends to handoff.md, leaving it dirty; pre-flight already allows `$PI/` dirt, and the re-run's `commit_stage` commits it.
- After a successful merge the tree is clean: handoff was committed before the merge and workflow-state is gitignored.
- The final log line says the branch is merged instead of "merge yourself".

### Merge-step progress in workflow state (FR-10)

`workflow-state.json` gains two fields, written by every `write_state`:

| Field | Value |
|---|---|
| `step` | merge stage only: `status-done`, `commit`, `push-branch`, `update-claude-101`, `merge`, `push-claude-101`; `""` elsewhere |
| `merge_commit` | sha of the merge commit on `claude-101` once the run is done; `""` before |

- `write_state` clears `step` when the stage changes; `write_step <name>` sets it and rewrites the state with the current stage, attempt and status. `fail_stage` keeps it, so a failed state names the failing step.
- `stage_merge` calls `write_step status-done` and `write_step commit` before its own two actions.
- The script's steps happen inside `merge_branch.sh`. With `MERGE_STEPS=1` it prints `step: <name>` on stdout before each of `push-branch`, `update-claude-101`, `merge` (skipped when already merged) and `push-claude-101`. The orchestrator reads its output line by line: a `step:` line calls `write_step`, other lines are collected for the log or the failure message, and a final `rc:<n>` line carries the exit code. Without `MERGE_STEPS` the script's output is unchanged, so manual use is unaffected.
- On success: `merge_commit=$(git rev-parse claude-101)` (the script has just pushed it), then `write_state done`.
- `WORKFLOW_STATE_LOG=<file>` (optional) appends every state written, one JSON line each. Tests use it to check step order; it is also a debugging aid. Unset, nothing changes.
- `load_state` ignores both fields: resume still uses `completed` and `status`; the merge script is idempotent, so a re-run restarts the stage from `status-done`.

## ADR

None. The change is local tooling that follows the existing orchestrator patterns.
