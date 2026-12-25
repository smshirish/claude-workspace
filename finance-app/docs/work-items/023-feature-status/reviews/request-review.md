# Requirements review: #23

**Date:** 2026-12-08 · **Verdict:** APPROVE with changes (applied to `requirements.md`)

## Changes applied

1. **Status column position:** decided last in the table (smallest diff to existing rows); open item closed.
2. **Feature title source** was undefined ("the work item's title"): now the `**Title:**` line of `request.md`, which every work item has.
3. **Missing backlog row** in the features script was unspecified: now an error with no change (pre-flight FR-6 already catches it in the pipeline; this covers manual use).
4. **AC 5–6** named an "orchestrator test harness" that does not exist: now a scratch clone with no paid agent runs; the method goes in the design.

## Considered, not changed

- **One script instead of two** (fold features into `reorder_backlog.py`): rejected. The backlog script is already shipped and tested; a separate features script keeps each small. The orchestrator makes two calls per transition.
- **Setting `done` at merge** instead of after E2E: user decision 3 (request.md).
- **features.md rows for process items:** user decision 4.

## Scope check

- No requirement beyond the request and decisions. Folder naming stays out (B-22).

## Addendum: merge step (2026-12-08)

Request: the last step before the change is marked done pushes the branch and merges it, through a separate script the pipeline calls. Added FR-8, FR-9 and AC 8–10; "merging" removed from Out of scope.

**Verdict:** APPROVE with changes (applied).

1. **Order of done status and merge:** set the backlog/features `done` status in the "pipeline complete" commit *before* the merge, so it reaches `claude-101` inside the merge. The run itself (workflow state) is marked done only after the merge. Setting the status after the merge would need a second commit made directly on `claude-101`, and a failure there would leave a merged item showing `in-progress`.
2. **Resume without E2E:** a failed merge (conflict, rejected push) must not need a paid E2E re-run to retry; FR-9 makes `merge` resumable.
3. **Agents still must not merge:** only the orchestrator, through the script, merges. The `git merge` deny rule for agents stays.

Considered, not changed:
- **Pull request instead of a direct merge:** `gh` is not authenticated and earlier items were merged directly into `claude-101`; out of scope.
- **Squash merge:** existing history uses `--no-ff` merges; kept.

## Addendum: merge-step progress in workflow state (2026-12-08)

Request: the new merge steps are recorded in the workflow state, so it is visible where the workflow is. Added FR-10 and AC 11.

**Verdict:** APPROVE with changes (applied).

1. **One `step` field, not new stages:** the push and merge sub-steps are one resumable unit (the script is idempotent), so they stay inside the `merge` stage; a `step` field shows progress without changing resume or `--from`.
2. **Failure keeps the step:** the reason a merge failed (conflict vs rejected push) is visible from the state alone, without reading the log.
3. **Record the result:** a done state names the merge commit, so the state alone says where the work landed.
