# Request

**Issue:** #17
**Title:** Move pipeline status files out of `docs/work-items/` into `pipeline/work-items/<id>/`

## Original idea

In the user's words (during #16): "handoff.md is part of work items. Work items are design documents. In my view, handoff.md should be part of pipeline. So under pipeline, there should be a work item folder, and that should contain the handoff.md."

Backlog: B-18 in `docs/backlog.md`.

## Why

- `docs/work-items/<id>/` mixes two kinds of files. `docs/work-items/README.md` already separates them in its tables, as "design & implementation documents" and "agent artifacts", but both live in the same folder.
- Moving the agent artifacts out leaves `docs/` with documents only. Status and run state then live with the pipeline that produces them.

## Rough scope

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

## Notes

- **`pipeline/` already holds other run output.** It contains run debris (`.last_*`, `archive/`) and requirements-agent's `REQUEST_<Feature>.md`. Decide whether those stay at the top level or also move under a clearer structure.
- **Coordination with `orchestrate.sh` runs.** Its stage commits use `git add -A`, so the move must not happen while a pipeline run is in progress.
- **`.claude/` stays read-only for agents.** Headless agents can't write to it, but `pipeline/` is already agent-writable, so the new location works with the existing protections.
- **Open question:** does `code-review.md` belong with the review records in `docs/`, or with the pipeline, since only the pipeline reviewer writes it? This draft keeps it in `docs/`, with the other review records.
- Depends on #16 (new `docs/ai-workflow.md` and `docs/backlog.md`). This branch starts from `feature/16-doc-restructure`.
