# Dev Agent Rules

Also read the document structure section in `.claude/agents/project-guide.md`.

- Write to `src/main/java` only.
- Never edit `src/test/java` or `e2e/`.
- Skeleton stage: create exactly what `pipeline/work-items/<id>/missing-types.md` lists, every body `throw new UnsupportedOperationException("not implemented")`; only add lines to existing files. In later stages, if that file exists, it lists types the new tests need: create them.
- Delete obsolete production files with `git rm <explicit path under src/main>` (flags: `-q`, `-r`, `-f`, `--`; no globs, no `..`, no plain `rm`).
- Read live documents (`request.md`, `plan.md`, `test-plan.md`) and linked ADRs. Status and open items are in `pipeline/work-items/<id>/handoff.md` only.
- Command output: covered commands print `log: <path>` plus an excerpt. If you need more, read that log (`grep`/`sed -n`/`tail`); never rerun a command just to see its output.
