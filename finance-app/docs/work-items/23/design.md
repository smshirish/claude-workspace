# Design

**Issue:** #23 · **Requirements:** [requirements.md](requirements.md)

## Overview

A new script, `tools/ai/features_status.py`, keeps `docs/features.md` in step with the work item. `orchestrate.sh` calls it alongside the existing `tools/ai/reorder_backlog.py status --issue` from one helper, `set_item_status`. The helper runs at spec start (its output goes into the start commit) and after E2E passes (its output goes into the "pipeline complete" commit). Pre-flight checks that the backlog has exactly one row for the item. A test script runs both paths in a scratch clone, with a stub `claude` on `PATH` so no paid agent runs.

## Components

| Component | Change | Notes |
|---|---|---|
| `docs/features.md` | Status column, last; all rows `done`; title `# Features`; intro text | FR-1 |
| `tools/ai/features_status.py` | **new** | FR-2 |
| `tools/ai/reorder_backlog.py` | `status`: keep row position when it stays in the same table; new `show --issue N` | FR-3, FR-6 |
| `.claude/orchestration/orchestrate.sh` | `set_item_status` helper; pre-flight check; calls in `start_publish` and before the final commit | FR-4–FR-7 |
| `tools/ai/test-status-wiring.sh` | **new**, scratch-clone test | AC 2–7 |

### features.md (FR-1)

Header becomes `| # | Feature | Notes | Goal | Work item | Status |`, and every existing row gets `| done |`. The intro reads:

> Features in progress and done. `orchestrate.sh` adds a row (Status `work started`) when a pipeline starts on a backlog `feature` or `bug`, and sets `done` when E2E passes. A person assigns the `#` number (new rows have `—`).

### features_status.py (FR-2)

```
features_status.py start|done <issue#> [--root DIR]
```

- `--root` is the finance-app directory. The default is `Path(__file__).resolve().parents[2]`. Paths used: `docs/features.md`, `docs/backlog.md` and `docs/work-items/<issue#>/request.md`. The test points `--root` at a scratch copy.
- The backlog lookup imports `load` and `Row` from `reorder_backlog` in the same folder (`sys.path` gets the script's folder). It matches `issue == "#<n>"` across the Open and Done rows.
  - 0 or more than 1 match: `exit("…")` with code 1, and no write.
- If the backlog type is not `feature` or `bug`: print `n/a (<type>)` and exit 0, with no write.
- features.md rows are parsed from the right, like the backlog: `Work item` = `cells[-3]` and `Status` = `cells[-2]`. Notes may contain `|`.
  - The table is the run of lines starting with `|` after the `| # |` header and its separator.
  - More than one row with Work item `#<n>`: exit 1, with no write.
  - No row: append `| — | <title> | | <goal> | #<n> | <status> |`. Title comes from the first line of request.md matching `^\*\*Title:\*\*\s*(.+)$`. If there is none, exit 1.
  - One row: replace only its last cell.
- The file is written only if the text changed, which makes the command idempotent. Prints `work started` or `done`, or `unchanged (<status>)` when there was nothing to change.

### reorder_backlog.py

- **Bug fix (needed for idempotency):** today `status` removes the row and appends it at the end of its type group, even when it stays in the Open table. Running `in-progress` on an open row therefore moves it down in priority. Fix: when the old and new statuses are on the same side of `CLOSED`, change the row in place. Move it only when it crosses between tables.
- **`show --issue N`:** prints `<ID> <type> <status>` for exactly one match and exits 0. With 0 or more than 1 matches, it exits 1 with the same message as `status`. Pre-flight uses this. It is read-only.

### orchestrate.sh (FR-4 to FR-7)

```bash
BACKLOG_TOOL="tools/ai/reorder_backlog.py"; FEATURES_TOOL="tools/ai/features_status.py"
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
- **Done (FR-5):** after the stage loop and before `write_state "done"`:
  - Set `CUR_STAGE=e2e` and call `set_item_status done`.
  - The existing `commit_stage "docs: pipeline complete…"` (`git add -A`) picks up backlog, features and handoff.
  - If this fails, `fail_stage` marks e2e failed and the message gives the two manual commands (`python3 tools/ai/reorder_backlog.py status --issue <n> done`, `python3 tools/ai/features_status.py done <n>`) plus `git commit`. Re-running `--from e2e` would repeat a paid E2E run, so the message does not suggest it.
- `--stage <s>` (ONLY) exits inside the loop and never reaches the done path, as today. Only a run that reaches the end sets `done`.
- A re-run at `--from spec` calls `in-progress` again, which is idempotent: no diff.
- The scope check in `commit_stage` only looks at `work-items/` paths, so the two docs files pass.

## Test approach

`tools/ai/test-status-wiring.sh` is self-contained. It exits non-zero on the first failure and prints `PASS: <n> checks`. It does not touch the real repo.

1. **Setup:**
   - `git clone -q` the repo into `mktemp -d`.
   - Create a scratch bare repo and set it as `origin`, so pushes never reach GitHub.
   - Check out a test branch from HEAD.
   - Add backlog rows: `#99` (feature), `#98` (process), and none for `#97`.
   - Write `docs/work-items/99/request.md` with `**Title:** Test feature 99`, then commit.
2. **Script checks (AC 2, 3):**
   - `features_status.py start 99`: one new row, exact text as in AC 2. A second run leaves `git diff` empty.
   - `done 99`: only the Status cell changes. A second run gives no diff.
   - `start 98`: prints `n/a (process)`, no diff, exit 0.
   - `start 97`: exit 1, no diff.
   - Reset the scratch tree afterwards.
3. **Stub agents:**
   - Prepend `$tmp/bin` to `PATH`.
   - `claude` writes `pipeline/work-items/99/result.json` as `{"stage":"e2e","result":"PASS","summary":"stub"}` and prints `{"total_cost_usd":0}`. `STUB_FAIL=1` makes it print the JSON and write nothing.
   - `mvn` exits 0.
4. **Pre-flight (AC 4):** `orchestrate.sh T97 --item 97` gives exit 4, the output names `#97`, HEAD is unchanged and no `pipeline/.last_*` file exists.
5. **Start path (AC 5):**
   - `STUB_FAIL=1 orchestrate.sh T99 --item 99 --stage spec`. The spec agent writes no result, so the stage fails after the start commit.
   - Assert that `git show --name-only` of the `docs: start T99 (#99)` commit lists request, handoff, backlog and features.
   - Assert that the backlog row is `in-progress` and the features row is `work started`.
   - Assert that the scratch origin has `feature/T99`.
6. **End path (AC 6):**
   - `orchestrate.sh T99 --item 99 --from e2e --force`. The stub writes PASS.
   - Assert the HEAD subject is `docs: pipeline complete for T99 (#99)`, that the commit includes backlog and features, that the `#99` row is under `## Done / dropped` with `done`, and that the features row is `done`.
   - Assert the handoff has both `backlog B-… → …` lines.
7. **AC 7:** `bash -n orchestrate.sh` and the existing `test-walls.sh`, run by hand as today.

Risk: the e2e stage's wall check (`stage-check.sh`) runs against the stub's writes. The stub writes only `result.json` under `pipeline/work-items/99/`, which the orchestrator expects. If the walls reject it, the test writes the result file from the stub through the same path the real agent uses. This is verified during implementation.

## ADR

None. The change is local tooling that follows the existing orchestrator patterns.
