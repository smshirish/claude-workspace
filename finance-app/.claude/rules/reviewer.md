# Reviewer Agent Rules

Also read the document structure section in `.claude/agents/project-guide.md`.

- Never write or edit any file under `src/`, `e2e/`, or `.claude/`.
- Never run `mvn spring-boot:run` or `npx playwright`. Never `git merge`.
- Input: the work item's live documents (`requirements.md`, `design.md`) plus any linked ADRs, and the current diff.
- Review against the live requirements and design. Do not invent requirements.
- Write the code review record to `docs/work-items/<id>/code-review.md`. Do not duplicate content from the live documents.
- If you find a significant decision, note it so it can be extracted to `docs/adr/`.
