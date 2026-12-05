# Work Items — Feature Documentation Structure

Each feature is tracked as a GitHub issue and documented under a dedicated folder.

Documents are split into two categories:

1. **Design & implementation documents** — needed to define and build the feature.
2. **Agent artifacts** — produced by agents to track progress, status, cost, and handoff.

Templates for all of these live in `finance-app/templates/`.

## Core principle: live documents vs review records

- **Live documents** (`requirements.md`, `design.md`) are the single source of truth. Agents read only these for what to build.
- **Review records** (`requirements-review.md`, `design-review.md`) hold commentary, findings, and decision history. They do **not** duplicate the content of the live document.
- After a review is complete and accepted changes are applied, the live document is updated. Closed items stay only in the review record.
- Open items are surfaced with a short link or reference in the live document (or in `handoff.md`) so agents see them without reading the full review.
- No duplication between a live document and its review.

## Architecture Decision Records (ADRs)

Significant decisions that should outlive a single work item are extracted into `docs/adr/`.

- Extract during design review (preferred) or as a short check when closing the work item.
- Link from the work item’s `design.md` under “Related ADRs”.
- Future agents read `docs/adr/` before making related decisions so they do not redo or ignore past choices.
- See `docs/adr/README.md` for the full process and template.

**Future work — agent instructions:** Minimal ADR instructions for agents live in `docs/adr/agent-instructions.md`. When agents are updated, copy them into `.claude/agents/project-guide.md` (preferred) so they are not forgotten.

## Folder layout

```
finance-app/work-items/
  <issue-number>/
    # Design & implementation documents
    request.md
    requirements.md                 # live
    requirements-review.md          # record
    design.md                       # live
    design-review.md                # record

    # Agent artifacts (examples)
    handoff.md
    cost.md
    result.json
    workflow-state.json

finance-app/docs/adr/
  README.md
  template.md
  agent-instructions.md
  NNNN-title.md
```

## Design & implementation documents

These are the inputs and permanent records of the design process.

| File | Role | Purpose |
|------|------|---------|
| `request.md` | Record | High-level original idea or request that started the feature |
| `requirements.md` | Live | Detailed requirements. Single source of truth for what to build. |
| `requirements-review.md` | Record | Simplicity rebuttal. Commentary and closed findings only. |
| `design.md` | Live | Plan / design document. Single source of truth for how to build. |
| `design-review.md` | Record | Review of the design. Commentary and closed findings only. |
| `docs/adr/NNNN-*.md` | Record | Significant decisions that outlive the work item. |

## Agent artifacts

These are outputs produced by agents while work is in progress. They track status, cost, and intermediate results. Some may be ephemeral.

| File | Purpose | Typical producer |
|------|---------|------------------|
| `handoff.md` | Live status: what's done, failing, next | Orchestrator / agents |
| `cost.md` | Token / cost notes for the feature | Cost-tracking step |
| `result.json` | Stage pass/fail contract | Each pipeline agent |
| `workflow-state.json` | Orchestrator state for resume/debug | Orchestrator |
| Draft reviews, transcripts, etc. | Intermediate agent outputs | Agents |

## Process

1. Create a GitHub issue for the feature.
2. Create the folder `work-items/<issue-number>/`.
3. Copy templates from `finance-app/templates/` and fill them in, in order (request → requirements → requirements-review → design → design-review).
4. After a review is accepted, update the live document with the approved changes. Leave the review as a historical record with no duplicated content.
5. During design review, extract any significant decisions into `docs/adr/` and link them from `design.md`.
6. As agents run, they read only the live documents (and linked ADRs) and write their artifacts into the same folder.
7. When closing the work item, do a short check for any missed ADRs.
8. Later pipeline stages continue to follow the same pattern.

## Naming

- Folder name = GitHub issue number (e.g. `42`).
- Design documents are plain Markdown.
- Agent artifacts may be Markdown or JSON as appropriate.
- Reviews are always a separate file named `<stage>-review.md`.
- ADRs are numbered `NNNN-short-title.md` under `docs/adr/`.

## Migration note

Older PLAN_*, REQUEST_*, REVIEW_*, COST_*, and HANDOFF files under `.claude/context/` remain for historical reference. New features use this work-items layout.
