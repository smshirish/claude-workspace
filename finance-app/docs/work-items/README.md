# Work Items

One folder per feature (named after its GitHub issue number).

Documents are split into two categories. See `../work-items.md` for the full process.

**Templates** live in `../../templates/`. Copy the ones you need into the issue folder.

## Design & implementation documents

| File | Purpose |
|------|---------|
| `request.md` | High-level original idea or request that started the feature |
| `requirements.md` | Detailed requirements, produced after asking questions |
| `requirements-review.md` | Rebuttal review focused on simplicity |
| `design.md` | Plan / design document |
| `design-review.md` | Review of the design |
| `code-review.md` | Code review rounds (pipeline reviewer) |

## Agent artifacts

Produced by agents to track progress, status, cost, and handoff. They live in `pipeline/work-items/<id>/`, not in this folder.

| File | Purpose |
|------|---------|
| `handoff.md` | Live status: what's done, failing, next |
| `cost.md` | Token / cost notes for the feature |
| `result.json` | Stage pass/fail contract |
| `workflow-state.json` | Orchestrator state for resume/debug |
| Other drafts / transcripts | Intermediate agent outputs |
