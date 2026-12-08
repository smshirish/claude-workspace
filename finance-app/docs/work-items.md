# Work Items — Feature Documentation Structure

Each feature is tracked as a GitHub issue and documented under a dedicated folder.

Documents are split into two categories:

1. **Design & implementation documents** — needed to define and build the feature. Folder: `docs/work-items/<id>/`.
2. **Agent artifacts** — produced by agents and the orchestrator to track progress, status, cost, and handoff. Folder: `pipeline/work-items/<id>/`.

Both folders use the same `<id>`: `<issue#>-<slug>`, the GitHub issue number plus the feature name in kebab-case (at most 30 characters), e.g. `20-gui-import`; the branch is `feature/<id>`. Items started before B-22 keep the bare `<issue#>` folders and `feature/<FeatureName>` branch; old folders are not renamed. `docs/` holds documents only; status and run state live with the pipeline that produces them.

Templates for all of these live in `finance-app/templates/`.

## Core principle: live documents vs review records

- **Live documents** (`requirements.md`, `design.md`) are the single source of truth. Agents read only these for what to build.
- **Review records** (`requirements-review.md`, `design-review.md`) hold commentary and closed findings. They do **not** duplicate the live document.
- **Status and open items** live only in `pipeline/work-items/<id>/handoff.md`.
- After a review is accepted, update the live document. Leave the review as a historical record.
- No duplication between a live document and its review.

## Architecture Decision Records (ADRs)

Significant decisions that should outlive a single work item are extracted into `docs/adr/`.

- Extract during design review (preferred).
- Closing check is optional and rare.
- Link from the work item’s `design.md` under “Related ADRs”.
- Future agents read `docs/adr/` before making related decisions.
- See `docs/adr/README.md`.

**Future work — agent instructions:** Minimal ADR instructions live in `docs/adr/agent-instructions.md`. When agents are updated, copy them into `.claude/agents/project-guide.md`.

## Folder layout

Work items start from a row in `docs/backlog.md` (see `docs/ai-workflow.md`, step 0).

```
finance-app/docs/work-items/
  <issue-number>/
    request.md
    requirements.md                 # live
    requirements-review.md          # record
    design.md                       # live
    design-review.md                # record
    code-review.md                  # record (pipeline reviewer rounds)

finance-app/pipeline/work-items/
  <issue-number>/
    handoff.md                      # status + open items (committed)
    cost.md                         # committed
    missing-types.md                # unit_test → skeleton/dev; removed once created (committed)
    result.json                     # gitignored
    workflow-state.json             # gitignored

finance-app/docs/adr/
  README.md
  template.md
  agent-instructions.md
  NNNN-title.md

finance-app/archive/.claude/context/   # old structure preserved exactly
    PLAN_*.md
    REQUEST_*.md
    REVIEW_*.md
    COST_*.md
    HANDOFF.md
    ...
```

Only `design.md` is used for design. There is no `plan.md`.

## Design & implementation documents

| File | Role | Purpose |
|------|------|---------|
| `request.md` | Record | High-level original idea |
| `requirements.md` | Live | Detailed requirements. Single source of truth for what to build. |
| `requirements-review.md` | Record | Simplicity rebuttal. No duplicated content. |
| `design.md` | Live | Design document. Single source of truth for how to build. |
| `design-review.md` | Record | Design review. No duplicated content. |
| `code-review.md` | Record | Code review rounds from the pipeline reviewer. |
| `docs/adr/NNNN-*.md` | Record | Significant decisions that outlive the work item. |

## Agent artifacts

All in `pipeline/work-items/<id>/`.

| File | Purpose | Typical producer | Committed |
|------|---------|------------------|-----------|
| `handoff.md` | Status, open items, what's done / next | Orchestrator / agents / humans | Yes |
| `cost.md` | Token / cost notes | Orchestrator | Yes |
| `missing-types.md` | Production types and members the new tests need (ADR-0006); removed once they exist | Unit Test Agent | Yes, while it exists |
| `result.json` | Stage pass/fail contract | Pipeline agents | No (gitignored) |
| `workflow-state.json` | Orchestrator state | Orchestrator | No (gitignored) |

## Process

1. Create a GitHub issue for the feature.
2. Create the folders `docs/work-items/<issue-number>/` (documents) and `pipeline/work-items/<issue-number>/` (handoff).
3. Copy templates and fill them in order (request → requirements → requirements-review → design → design-review).
4. After a review is accepted, update the live document. Leave the review as a record.
5. During design review, extract significant decisions into `docs/adr/` and link them from `design.md`.
6. Agents read only the live documents, linked ADRs, and `pipeline/work-items/<id>/handoff.md` for status.
7. Later stages follow the same pattern.

## Naming

- Folder name = GitHub issue number (e.g. `42`).
- Reviews are named `<stage>-review.md`.
- ADRs are numbered `NNNN-short-title.md` under `docs/adr/`.

## Migration note

Old files from the former context folder (PLAN_*, REQUEST_*, REVIEW_*, COST_*, HANDOFF, etc.) were moved **unchanged** to `archive/.claude/context/`, so the original structure is preserved exactly.

Example:
```
archive/
  .claude/
    context/
      PLAN_B_FilterBar.md
      REQUEST_B_FilterBar.md
      ...
```

Do not edit the contents of these files when moving them. New features use the work-items layout.
