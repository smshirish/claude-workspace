# Work Item: 017 - Move pipeline status files out of `docs/work-items/` into `pipeline/work-items/<id>/`

**Status:** `Done`  
**Created:** 2026-12-06  
**Issue:** #17  
**Title:** Move pipeline status files out of `docs/work-items/` into `pipeline/work-items/<id>/`

## 1. Objective

Separate design documents from agent artifacts:

- `docs/work-items/<id>/` keeps only design documents and review records.
- The agent artifacts (`handoff.md`, `cost.md`, `result.json`, `workflow-state.json`) move to `pipeline/work-items/<id>/`.

The orchestrator, agent rules, documentation, templates, git ignore rules and the existing work items are updated to match. Pipeline behaviour is otherwise unchanged.

## 2. Context & Background

### Questions asked

- Where do the artifacts go? → `pipeline/work-items/<id>/`, named after the GitHub issue number, the same key as `docs/work-items/<id>/`.
- Does `code-review.md` move? → No. It is a review record, like `requirements-review.md` and `design-review.md`, so it stays in `docs/work-items/<id>/`. *(Default taken in the request; the human confirms in review.)*
- Does the other content of `pipeline/` move (`.last_*` debris, `archive/`, `REQUEST_<Feature>.md`)? → No. Only the per-item artifacts move. *(Default: smallest change.)*
- Which files are committed? → `handoff.md` and `cost.md` stay tracked. `result.json` and `workflow-state.json` stay gitignored, as today.
- Is the agent write-protection model unchanged? → Yes. `pipeline/` is already agent-writable, and `.claude/` stays protected.

## Requirements

### Layout

1. `docs/work-items/<id>/` holds only these files:
   - `request.md`
   - `requirements.md`
   - `requirements-review.md`
   - `design.md`
   - `design-review.md`
   - `code-review.md`
2. `pipeline/work-items/<id>/` holds `handoff.md`, `cost.md`, `result.json` and `workflow-state.json` for the same `<id>`.

### Orchestrator (`.claude/orchestration/`)

3. **Artifact paths.** `orchestrate.sh` reads and writes `HANDOFF_FILE`, `COST_FILE`, `STATE_FILE` and `RESULT_FILE` under `pipeline/work-items/<id>/` and creates that folder when it is missing. The live documents and review records stay under `docs/work-items/<id>/`.
4. **Agent prompts.** The prompts `orchestrate.sh` builds name the new artifact paths.
5. **Pre-flight dirty-tree check.** `handoff.md` and `cost.md` at the new paths are still treated as orchestrator-owned.
6. **Stage commits.** Stage commits still include `handoff.md` and `cost.md`, so `git add -A` must pick them up at the new paths.
7. **Out-of-scope guard.** The guard in `commit_stage` also rejects staged files under another item's `pipeline/work-items/<other-id>/`.
8. **Archiving old state.** It still works: a superseded `workflow-state.json` goes to `pipeline/archive/` as today.
9. **Header comments.** The comments in `orchestrate.sh` describe the new layout.
10. **Write scopes.** Agents can write the new artifact paths: settings in `settings/*.json`, hooks in `hooks/policy.sh` and `role-guard.sh`. No agent gains write access it did not have before, apart from the new artifact folder.
11. **`hooks/test-walls.sh`.** It covers the new paths: allowed `result.json` writes under `pipeline/work-items/<id>/`, and review records still allowed under `docs/work-items/<id>/`. All checks pass.

### Git

12. `.gitignore` ignores `pipeline/work-items/*/result.json` and `pipeline/work-items/*/workflow-state.json`, and no longer lists the old `docs/work-items/*/` entries. `handoff.md` and `cost.md` under `pipeline/work-items/` are not ignored.

### Rules and documentation

13. These files point to the new artifact location:
    - Rules and agent guides: `.claude/rules/dev.md`, `spec.md` and `doc-review.md`; `.claude/agents/project-guide.md`; `docs/adr/agent-instructions.md`.
    - Project docs: `CLAUDE.md`, `docs/work-items.md`, `docs/work-items/README.md`, `docs/agentic-workflow.md` and `docs/ai-workflow.md`.
    - Templates: `templates/README.md`, `templates/design.md` and `templates/requirements.md`.
14. `docs/work-items.md` describes both folders and the split between them.

### Existing work items

15. **Move existing artifacts.** The artifacts of every existing work item move with `git mv`, so history is kept: `handoff.md` and `cost.md` for #8, #13, #16 and #17. Gitignored `result.json` and `workflow-state.json` files on disk move with a plain `mv`.
16. **Links.** Links inside the moved files and the live documents that point to the old artifact paths are updated.

## 3. Acceptance Criteria

- [ ] No `handoff.md`, `cost.md`, `result.json` or `workflow-state.json` remains under `docs/work-items/`.
- [ ] `git log --follow pipeline/work-items/13/handoff.md` shows its history from before the move.
- [ ] Running `grep -rnE "work-items/[^/ ]+/(handoff|cost)\.md|work-items/<[^>]+>/(handoff|cost|result|workflow-state)" --exclude-dir={archive,ai,target,node_modules,.git}` finds no paths under `docs/work-items/` for these files.
- [ ] `git check-ignore` reports `pipeline/work-items/13/result.json` as ignored, and `pipeline/work-items/13/handoff.md` as not ignored.
- [ ] `hooks/test-walls.sh` passes.
- [ ] An `orchestrate.sh` pre-flight on a clean tree succeeds and does not report the new artifact files as dirty. It is tested with the existing fake-claude harness, or a dry run that stops after pre-flight; no paid agent run is needed.
- [ ] The out-of-scope guard rejects a staged file under another item's `pipeline/work-items/<other-id>/`.

## 4. Constraints & Out of Scope

- Restructuring the rest of `pipeline/` (`.last_*`, `archive/`, `REQUEST_<Feature>.md`).
- Changing artifact contents or formats, stage order, models, retry caps or cost limits.
- Moving review records, including `code-review.md`.
- Files under `archive/`.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.

Do not run `orchestrate.sh` for real while making this change: its stage commits use `git add -A`.

## Original request

### Original idea

In the user's words (during #16): "handoff.md is part of work items. Work items are design documents. In my view, handoff.md should be part of pipeline. So under pipeline, there should be a work item folder, and that should contain the handoff.md."

Backlog: B-18 in `docs/backlog.md`.

### Why

- `docs/work-items/<id>/` mixes two kinds of files. `docs/work-items/README.md` already separates them in its tables, as "design & implementation documents" and "agent artifacts", but both live in the same folder.
- Moving the agent artifacts out leaves `docs/` with documents only. Status and run state then live with the pipeline that produces them.

### Rough scope

**Target layout:**

```
docs/work-items/<id>/            design documents and review records
  request.md, requirements.md, requirements-review.md,
  design.md, design-review.md, code-review.md

pipeline/work-items/<id>/        agent artifacts
  handoff.md, cost.md            (committed)
  result.json, workflow-state.json (gitignored, as today)
```

**Files to update** (found by grepping for the artifact names):

- **Pipeline:** `.claude/orchestration/orchestrate.sh`, `.claude/orchestration/hooks/test-walls.sh`, and the agent settings in `.claude/orchestration/settings/*.json` (write scopes).
- **Rules and agent guides:** `.claude/rules/dev.md`, `spec.md` and `doc-review.md`; `.claude/agents/project-guide.md`; `docs/adr/agent-instructions.md`.
- **Documentation:** `CLAUDE.md`, `docs/work-items.md`, `docs/work-items/README.md`, `docs/agentic-workflow.md`, `docs/ai-workflow.md`, and `templates/` (README, design, requirements).
- **Git:** `.gitignore`. Today it ignores `docs/work-items/*/result.json` and `workflow-state.json`, and parts of `pipeline/`. The new paths must keep `handoff.md` and `cost.md` tracked.
- **Existing work items:** move the artifacts of #8, #13 and #16 with `git mv` so history is kept.

### Notes

- **`pipeline/` already holds other run output.** It contains run debris (`.last_*`, `archive/`) and requirements-agent's `REQUEST_<Feature>.md`. Decide whether those stay at the top level or also move under a clearer structure.
- **Coordination with `orchestrate.sh` runs.** Its stage commits use `git add -A`, so the move must not happen while a pipeline run is in progress.
- **`.claude/` stays read-only for agents.** Headless agents can't write to it, but `pipeline/` is already agent-writable, so the new location works with the existing protections.
- **Open question:** does `code-review.md` belong with the review records in `docs/`, or with the pipeline, since only the pipeline reviewer writes it? This draft keeps it in `docs/`, with the other review records.
- Depends on #16 (new `docs/ai-workflow.md` and `docs/backlog.md`). This branch starts from `feature/16-doc-restructure`.
