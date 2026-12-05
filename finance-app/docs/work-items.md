# Work Items — Feature Documentation Structure

Each feature is tracked as a GitHub issue and documented under a dedicated folder.

Documents are split into two categories:

1. **Design & implementation documents** — needed to define and build the feature.
2. **Agent artifacts** — produced by agents to track progress, status, cost, and handoff.

Templates for all of these live in `finance-app/templates/`.

## Folder layout

```
finance-app/work-items/
  <issue-number>/
    # Design & implementation documents
    request.md
    requirements.md
    requirements-review.md
    design.md
    design-review.md

    # Agent artifacts (examples)
    handoff.md
    cost.md
    result.json
    workflow-state.json
```

## Design & implementation documents

These are the inputs and permanent records of the design process.

| File | Purpose |
|------|---------|
| `request.md` | High-level original idea or request that started the feature |
| `requirements.md` | Detailed requirements, produced after asking questions |
| `requirements-review.md` | Rebuttal review focused on simplicity |
| `design.md` | Plan / design document |
| `design-review.md` | Review of the design |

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
4. As agents run, they write their artifacts into the same folder (using the corresponding templates).
5. Later pipeline stages continue to follow the same pattern.

## Naming

- Folder name = GitHub issue number (e.g. `42`).
- Design documents are plain Markdown.
- Agent artifacts may be Markdown or JSON as appropriate.
- Reviews are always a separate file named `<stage>-review.md`.

## Migration note

Older PLAN_*, REQUEST_*, REVIEW_*, COST_*, and HANDOFF files under `.claude/context/` remain for historical reference. New features use this work-items layout.
