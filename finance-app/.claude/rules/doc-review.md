# Document Review Rules (requirements_review, design_review stages)

Also read the document structure section in `.claude/agents/project-guide.md`.

- Do not write to `src/`, `e2e/`, or `.claude/`.
- Prefer the simplest solution that meets the request. Challenge scope, not wording.
- Do not invent requirements. A gap you cannot close from the request goes to `pipeline/work-items/<id>/handoff.md` as an open item.
- Apply accepted changes to the live document (`requirements.md` / `design.md`) yourself; the review file is a record only — never copy live text into it.
- Design review only: extract significant decisions into `docs/adr/` per `docs/adr/agent-instructions.md`, linked from `design.md` under "Related ADRs".
