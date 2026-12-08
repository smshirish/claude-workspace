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
- **Folder naming:** `docs/work-items/<id>-<short-description>/` and `pipeline/work-items/<id>-<short-description>/` (as B-22).

## Open questions

1. Folder naming overlaps B-22 (which also renames branches and updates `bin/status.sh`). Do it here and close B-22, or leave naming to B-22?
2. Rename existing folders (`8`, `13`, `16`–`22`), or only new ones?
3. Feature number (`#` column, e.g. `2.8`) for a new row: who picks it — script (next minor number), or a `--feature-no` argument?
4. Which stage is "implementation starts": pipeline start (spec), or the `dev` stage? Which is "done": after `e2e`, or at merge into `claude-101` (the orchestrator never merges)?
5. Does a `process` item (no app feature) get a features.md row?

## Notes

- GitHub issue #23 not created yet: `gh` is not authenticated in the dev container.
