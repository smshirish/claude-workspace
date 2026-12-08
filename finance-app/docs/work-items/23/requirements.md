# Requirements: Pipeline keeps features.md and backlog status up to date

**Issue:** #23 · **Backlog:** B-32 · **Goal:** G-C2 (traceable runs)

## Scope

`orchestrate.sh` updates `docs/backlog.md` and `docs/features.md` for its work item through scripts, at pipeline start and after E2E passes. No agent edits these files for status. As its last step, before the run is marked done, it pushes the branch and merges it into `claude-101` through a separate script (FR-8, FR-9).

Out of scope: work-item folder and branch naming (B-22); status for interactive (non-pipeline) work; merging by agents (they still must not merge); pull requests.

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
- Uses the existing `tools/ai/backlog.py status --issue <issue#> in-progress|done`.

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

**FR-8 merge script** (`tools/ai/`)
- Given a branch and issue number, it pushes the branch to `origin`, merges it into `claude-101` with `--no-ff` and the message `Merge <branch> (#<issue#>) into claude-101`, and pushes `claude-101`.
- It brings local `claude-101` up to date with `origin/claude-101` first (fast-forward only).
- It never changes the caller's checkout or working tree.
- A branch already merged into `claude-101` is not merged again; the script only pushes. Running it twice changes nothing the second time.
- Any failure (push rejected, `claude-101` diverged from origin, merge conflict) exits non-zero with a message naming the cause; a conflicting merge is aborted, so `claude-101` is unchanged.

**FR-9 orchestrator: merge step**
- After E2E passes, a final `merge` step runs. It sets the done status (FR-5), makes the "pipeline complete" commit, then calls the merge script.
- The run is marked done (workflow state `done`) only after the merge script succeeds.
- If the merge script fails, the step fails (`fail_stage`), the run is not done, and a re-run resumes at the merge step without repeating E2E.

**FR-10 workflow state shows the merge step's progress**
- While the merge stage runs, `workflow-state.json` names the step in progress: done status set, "pipeline complete" commit, branch push, `claude-101` update, merge, `claude-101` push.
- A failed merge stage leaves the state at the step that failed.
- A finished run's state records the merge commit on `claude-101`.
- Outside the merge stage the step is empty.

## Acceptance criteria

1. features.md has a Status column; all current rows are `done`; intro text updated.
2. On a scratch copy: features `start 99` for a `feature` row adds one row `| — | <title> | | <goal> | #99 | work started |`; `done 99` changes only its Status. Both run twice give no diff the second time.
3. features `start` for a `process` backlog row leaves features.md unchanged and exits 0.
4. `orchestrate.sh` with no backlog row for the issue stops in pre-flight; no agent runs, nothing is committed.
5. In a scratch clone (no paid agent runs; method in the design's Test approach), the start path produces a start commit with request, handoff, backlog (in-progress) and features (work started).
6. In the same way, the end path produces a "pipeline complete" commit with backlog (done, row in Done table) and features (done).
7. `bash -n orchestrate.sh` passes; existing `test-walls.sh` cases still pass.
8. In the scratch clone, a run that passes E2E ends with `origin/claude-101` holding a `Merge feature/<F> (#<n>) into claude-101` commit whose second parent is the branch tip, including the done status; the checkout is still on the feature branch and workflow state is `done`.
9. In the scratch clone, with a conflicting commit on `origin/claude-101`, the merge step fails: exit 1, `origin/claude-101` unchanged, checkout still on the feature branch, no leftover worktree, state `failed` at `merge`. After the conflict is removed, a plain re-run (no `--from`) resumes at `merge` and succeeds without running E2E.
10. Running the merge script again on a merged branch exits 0 and creates no commit.
11. In the scratch clone, the failed merge of AC 9 leaves state `step` = `merge`; the successful re-run leaves `step` empty and `merge_commit` equal to origin `claude-101`'s merge commit. Every step is written in order during the run (checked with a state-history log).

## Open items

- None
