# Templates

Shared templates for feature documentation. Copy into `docs/work-items/<issue-number>/` and fill in.

## Design & implementation

| Template | Role | Use for |
|----------|------|---------|
| `request.md` | Record | High-level original idea |
| `requirements.md` | Live | Detailed requirements after Q&A. Single source of truth. |
| `requirements-review.md` | Record | Simplicity rebuttal. No duplicated content. |
| `design.md` | Live | Design document. Single source of truth for how to build. |
| `design-review.md` | Record | Design review. No duplicated content. |

Only `design.md` is used for design. There is no `plan.md`.

## Agent artifacts

| Template | Use for |
|----------|---------|
| `handoff.md` | Status, open items, and handoff. Copy into `pipeline/work-items/<issue-number>/`. |
| `cost.md` | Cost / token notes. Lives in `pipeline/work-items/<issue-number>/`. |
| `review.md` | Generic review notes |

Status and open items live only in `pipeline/work-items/<issue-number>/handoff.md`.

See `../docs/work-items.md` for the full process.
