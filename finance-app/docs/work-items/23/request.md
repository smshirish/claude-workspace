# Request

**Issue:** #23
**Title:** Pipeline keeps features.md and backlog status up to date

## Original idea

In the user's words (2026-12-08):

- "Feature.md should be updated as part of the orchestration pipeline, so that when a feature starts implementation, there is a status mentioned, work started. When it is done, each done feature is marked in feature.md, and this should be done by having a Python script or a bash script. To support this goal, add a status item to the feature table. The Python script should look up the feature by ID and update the status at the start of feature and at the end of feature."
- "The work items subfolders should have the work item number and a very small introductory text as part of the folder so that it is recognizable by looking at the work items directory what each subfolder refers to."
- The orchestrator uses `tools/ai/reorder_backlog.py` to mark a backlog item in progress or closed.

Backlog: B-32 in `docs/backlog.md` (goal G-C2, traceable runs).

## Why

- `features.md` and `backlog.md` are updated by hand today and drift: B-3, B-4 and B-24 are done but still in the Open table; #21 handoff was stale after merge.
- A script makes the update deterministic (Goal C) instead of relying on an agent or a person remembering.
- Numeric work-item folders (`13`, `16` … `22`) do not say what they are.

## Rough scope

- **features.md:** add a Status column (`work started` / `done`); intro text changes from shipped-only to in-progress and done features.
- **Script** (Python, under `tools/ai/`): find the features row by work-item ID; set Status; add the row if missing.
- **Backlog:** `orchestrate.sh` calls `tools/ai/reorder_backlog.py status --issue <id> in-progress` at start and `done` at the end.
- **Orchestrator hooks:** call both scripts at pipeline start and after the last stage passes; changes go into the stage commits.

## Decisions (user, 2026-12-08)

1. Folder naming is left to B-22; removed from B-32.
2. `work started` / `in-progress` is set at pipeline start (spec stage).
3. `done` is set by `orchestrate.sh` after E2E passes; it lands in `claude-101` with the merge.
4. Only work items whose backlog Type is `feature` or `bug` get a features.md row; backlog status is updated for every type.

## Notes

- GitHub issue #23 not created yet: `gh` is not authenticated in the dev container.
