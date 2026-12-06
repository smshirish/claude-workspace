# Request

**Issue:** #18
**Title:** Cross-branch status view for work items

## Original idea

In the user's words (during #17): "Does it make sense to move handoff.md out of pipeline/work-items and keep it under pipeline directly (one global file for all work items, each one appending and not creating or deleting). This can be global status so parallel agent work sees each other's work. This will also mean at start of work, branch must be committed and pushed to make it visible."

Backlog: B-19 in `docs/backlog.md`.

## Why

- Parallel work items run on separate `feature/*` branches. No agent or human can see the others' status without checking out each branch.
- A single global `pipeline/handoff.md` was rejected during #17 (see `docs/work-items/17/design-review.md`, "Simplicity"):
  - each branch has its own copy, so parallel work stays invisible;
  - appends to the same file conflict at merge;
  - every agent reads it, so it costs tokens.
- A read-only view gives the same visibility. It writes nothing, so nothing can conflict.

## Rough scope

- **Status view:** a read-only script (location to decide, e.g. `bin/` or `.claude/orchestration/`).
  - Runs `git fetch`.
  - For each remote `feature/*` branch, reads `pipeline/work-items/<id>/handoff.md` with `git show origin/<branch>:<path>`.
  - Prints one line per work item: issue, branch, title, current stage (last checked box), and open-item count.
- **Commit and push at start:** step 0 in `docs/ai-workflow.md` commits `request.md` and `handoff.md` and pushes the branch, so a new item is visible straight away. Possibly the same in `orchestrate.sh` before the first stage.

## Open questions

1. Where does the script live, and is it also exposed to the `project-guide` agent?
2. Include the integration branch (`claude-101`) to show Done items, or only `feature/*`?
3. Should `orchestrate.sh` push at start, or only the interactive workflow?
4. Is an offline mode needed (no `git fetch`, local refs only)?

## Notes

- Read-only: no writes to any branch, no merge.
