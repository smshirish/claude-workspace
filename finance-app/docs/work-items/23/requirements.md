# Requirements: Pipeline keeps features.md and backlog status up to date

**Issue:** #23 · **Backlog:** B-32 · **Goal:** G-C2 (traceable runs)

## Scope

`orchestrate.sh` updates `docs/backlog.md` and `docs/features.md` for its work item through scripts, at pipeline start and after E2E passes. No agent edits these files for status.

Out of scope: work-item folder and branch naming (B-22); merging; status for interactive (non-pipeline) work.

## Functional requirements

**FR-1 features.md Status column**
- The features table gets a `Status` column, last, with values `work started` or `done`.
- Existing rows get `done`.
- Intro text says the file lists features in progress and done, not only shipped ones.

**FR-2 features script** (Python, `tools/ai/`)
- `start <issue#>`: find the row whose Work item is `#<issue#>`; set Status `work started`. If there is no row, add one at the end of the table.
- `done <issue#>`: same lookup; set Status `done`; add the row if missing.
- A new row has `#` = `—` (a person assigns the number), Feature = the `**Title:**` line of `docs/work-items/<issue#>/request.md`, Goal = the backlog row's Goal, Work item = `#<issue#>`, Notes empty.
- Backlog row not found for the issue: error, file unchanged, non-zero exit.
- Only work items whose backlog Type is `feature` or `bug` get a row. For other types the script changes nothing and exits 0.
- More than one row for the issue: error, file unchanged, non-zero exit.
- Running the same command twice changes nothing the second time.

**FR-3 backlog status**
- Uses the existing `tools/ai/reorder_backlog.py status --issue <issue#> in-progress|done`.

**FR-4 orchestrator: start**
- When the pipeline starts at `spec`, `orchestrate.sh` sets the backlog row to `in-progress` and runs features `start`.
- These changes are in the start commit (with `request.md` and `handoff.md`), before the branch is pushed.

**FR-5 orchestrator: done**
- After E2E passes, `orchestrate.sh` sets the backlog row to `done` (the row moves to the Done table) and runs features `done`.
- These changes are in the "pipeline complete" commit, so they reach `claude-101` with the merge.

**FR-6 fail fast**
- Pre-flight checks that `docs/backlog.md` has exactly one row with Issue `#<issue#>`. If not, the run stops before any paid stage, with a message naming the issue.
- If a status script fails during the run, the stage fails (`fail_stage`); no partial commit.

**FR-7 traceability**
- Each status change adds a line to the handoff Pipeline log (e.g. `backlog B-32 → in-progress; features: work started`).

## Acceptance criteria

1. features.md has a Status column; all current rows are `done`; intro text updated.
2. On a scratch copy: features `start 99` for a `feature` row adds one row `| — | <title> | | <goal> | #99 | work started |`; `done 99` changes only its Status. Both run twice give no diff the second time.
3. features `start` for a `process` backlog row leaves features.md unchanged and exits 0.
4. `orchestrate.sh` with no backlog row for the issue stops in pre-flight; no agent runs, nothing is committed.
5. In a scratch clone (no paid agent runs; method in the design's Test approach), the start path produces a start commit with request, handoff, backlog (in-progress) and features (work started).
6. In the same way, the end path produces a "pipeline complete" commit with backlog (done, row in Done table) and features (done).
7. `bash -n orchestrate.sh` passes; existing `test-walls.sh` cases still pass.

## Open items

- None
