# Work Items — Feature Documentation Structure

Each feature is tracked as a GitHub issue and documented under a dedicated folder.

## Folder layout

```
finance-app/work-items/
  <issue-number>/
    request.md
    requirements.md
    requirements-review.md
    design.md
    design-review.md
    # later pipeline artifacts follow the same pattern
```

## Process

1. Create a GitHub issue for the feature.
2. Create the folder `work-items/<issue-number>/`.
3. **request.md** — The high-level idea or original request that originated the feature. Captures raw intent before clarification.
4. **requirements.md** — Detailed requirements produced after asking clarifying questions and writing a clear, concise statement of what must be built.
5. **requirements-review.md** — A rebuttal-style review whose primary goal is simplicity. Challenge scope, remove unnecessary complexity, and confirm the requirements are minimal and clear.
6. **design.md** — The plan / design document (architecture, components, data flow, test approach).
7. **design-review.md** — Review of the design for correctness, simplicity, and alignment with the requirements.
8. Subsequent pipeline stages (implementation notes, unit tests, E2E, final review, handoff) live in the same folder and follow the same "artifact + review" pattern.

## Naming

- Folder name = GitHub issue number (e.g. `42`).
- All documents are plain Markdown.
- Reviews are always a separate file named `<stage>-review.md`.

## Migration note

Older PLAN_*, REQUEST_*, and REVIEW_* files under `.claude/context/` remain for historical reference. New features use this work-items layout.
