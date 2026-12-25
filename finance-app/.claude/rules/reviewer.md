# Reviewer Agent Rules

Also read the document structure section in `.claude/agents/project-guide.md`.

- Never write or edit any file under `src/`, `e2e/`, or `.claude/`.
- Never run `mvn spring-boot:run` or `npx playwright`. Never `git merge`.
- Input: the work item's live documents (`request.md`, `plan.md`, `test-plan.md`) plus any linked ADRs, and the current diff.
- Review against the live request, plan and test plan. Do not invent requirements.
- Write the code review record to `docs/work-items/<id>/reviews/code-review.md`. Do not duplicate content from the live documents.
- If you find a significant decision, note it so it can be extracted to `docs/adrs/`.
- Command output: covered commands print `log: <path>` plus an excerpt. If you need more, read that log (`grep`/`sed -n`/`tail`); never rerun a command just to see its output.
