# Work Item: 018 - Cross-branch status view for work items

**Status:** `Done`  
**Created:** 2026-12-06  
**Issue:** #18  
**Title:** Cross-branch status view for work items

## 1. Objective

A read-only command, `bin/status.sh`, lists the status of every in-flight work item across all remote `feature/*` branches. Each line is read from that branch's `pipeline/work-items/<id>/handoff.md`. The command writes nothing, so it cannot conflict.

So that a new item shows up straight away, the branch is committed and pushed when a work item starts. This applies both in the interactive workflow and in `orchestrate.sh`.

## 2. Context & Background

### Questions asked

- Where does the script live? → `bin/status.sh`, next to `start.sh` and `stop.sh`. `project-guide` can run it through Bash.
- Which branches are listed? → Remote `feature/*` only. Done items are already in the Done table of `docs/backlog.md`.
- Does `orchestrate.sh` push at start? → Yes, before the first paid stage. If the push fails, it warns and continues.
- Are inherited handoffs listed? → No. Only handoffs changed on the branch are listed, compared with `origin/claude-101` (decided during implementation).
- Is there an offline mode? → Yes, `--no-fetch`. The script fetches by default, and if the fetch fails it warns and continues with the existing refs.

## Requirements

### Status view (`bin/status.sh`)

1. By default it runs `git fetch --prune origin`. If the fetch fails, it prints a warning to stderr and continues with the existing `origin/*` refs.
2. `--no-fetch` skips the fetch.
3. It lists every `origin/feature/*` branch that has at least one `finance-app/pipeline/work-items/<id>/handoff.md`. It reads each file with `git show` and never checks out a branch.
4. It prints one line per handoff, sorted by issue number, with these fields:
   - `#<id>`;
   - the branch name, without `origin/`;
   - the stage: the last checked item in `## Status`, or `-` if none is checked;
   - the number of open items: bullets under `## Open items`, not counting `None`;
   - the date on the `Last updated` line;
   - the feature: the `**Feature:**` value.
5. A branch lists only the handoffs it changed relative to the integration branch: `git diff <base>...<branch>`, where the base is `STATUS_BASE` and defaults to `origin/claude-101`. Handoffs inherited from the base are not in flight on that branch. If the base ref is missing, it warns and lists every handoff. *(Changed during implementation: on the real repository, each branch repeated every merged item.)*
6. A branch with no handoff is skipped silently.
7. If no branches match, it prints `no in-flight work items` and exits 0.
8. It is read-only. It never writes to the working tree, the index or any branch. Its only git write is the fetch, which updates remote-tracking refs.
9. It works from any directory inside the repository.
10. Exit codes:
    - 0 on success, including when the fetch fails;
    - 1 if it is run outside a git repository.
11. `-h` or `--help` prints usage.

### Commit and push at start

12. **Interactive workflow:** step 0 in `docs/ai-workflow.md` creates the branch, commits `request.md` and `handoff.md`, and pushes with `git push -u origin <branch>`.
13. **`orchestrate.sh`:** after the branch checkout and before the first stage runs, it pushes the branch with `git push -u origin "$BRANCH"`.
    - If the start stage is `spec`, it first commits the item's `request.md` and `handoff.md`, but only if they have uncommitted changes. It commits only those paths, never `git add -A`.
    - If the push fails, it logs a warning and continues. It does not exit, and no stage runs before the push attempt.
14. The final log line of `orchestrate.sh` ("does not push or merge") is changed to say that the orchestrator pushes but does not merge.

### Documentation

15. `docs/ai-workflow.md` and `docs/agentic-workflow.md` describe the push at start and `bin/status.sh`.
16. `.claude/agents/project-guide.md` names `bin/status.sh` as the source for cross-branch status questions.

## 3. Acceptance Criteria

Not recorded separately; see Requirements.

## 4. Constraints & Out of Scope

- Any write to a shared status file.
- Listing `claude-101`, `main` or other non-`feature/*` branches.
- Changing the handoff template.

## Original request

### Original idea

In the user's words (during #17): "Does it make sense to move handoff.md out of pipeline/work-items and keep it under pipeline directly (one global file for all work items, each one appending and not creating or deleting). This can be global status so parallel agent work sees each other's work. This will also mean at start of work, branch must be committed and pushed to make it visible."

Backlog: B-19 in `docs/backlog.md`.

### Why

- Parallel work items run on separate `feature/*` branches. No agent or human can see the others' status without checking out each branch.
- A single global `pipeline/handoff.md` was rejected during #17 (see `docs/work-items/17/design-review.md`, "Simplicity"):
  - each branch has its own copy, so parallel work stays invisible;
  - appends to the same file conflict at merge;
  - every agent reads it, so it costs tokens.
- A read-only view gives the same visibility. It writes nothing, so nothing can conflict.

### Rough scope

- **Status view:** a read-only script (location to decide, e.g. `bin/` or `.claude/orchestration/`).
  - Runs `git fetch`.
  - For each remote `feature/*` branch, reads `pipeline/work-items/<id>/handoff.md` with `git show origin/<branch>:<path>`.
  - Prints one line per work item: issue, branch, title, current stage (last checked box), and open-item count.
- **Commit and push at start:** step 0 in `docs/ai-workflow.md` commits `request.md` and `handoff.md` and pushes the branch, so a new item is visible straight away. Possibly the same in `orchestrate.sh` before the first stage.

### Open questions

1. Where does the script live, and is it also exposed to the `project-guide` agent?
2. Include the integration branch (`claude-101`) to show Done items, or only `feature/*`?
3. Should `orchestrate.sh` push at start, or only the interactive workflow?
4. Is an offline mode needed (no `git fetch`, local refs only)?

### Notes

- Read-only: no writes to any branch, no merge.
