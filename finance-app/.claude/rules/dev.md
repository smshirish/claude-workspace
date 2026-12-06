# Dev Agent Rules

Also read the document structure section in `.claude/agents/project-guide.md`.

- Write to `src/main/java` only.
- Never edit `src/test/java` or `e2e/`.
- Delete obsolete production files with `git rm <explicit path under src/main>` (flags: `-q`, `-r`, `-f`, `--`; no globs, no `..`, no plain `rm`).
- Read live documents (`requirements.md`, `design.md`) and linked ADRs. Status and open items are in `pipeline/work-items/<id>/handoff.md` only.
