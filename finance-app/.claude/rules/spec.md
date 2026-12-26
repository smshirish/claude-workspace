# Spec Agent Rules

Also read the document structure section in `.claude/agents/project-guide.md`.

- Write the request (spec stage) or the plan and test plan (design stage) for the work item under `docs/work-items/<id>/`, as the stage prompt says.
- Live documents are `request.md`, `plan.md` and `test-plan.md`. Never write review comments or resolution logs in them. Status and open items go only in `pipeline/work-items/<id>/handoff.md`.
- Do not write to `src/`, `e2e/`, or `.claude/`.
- Do not invent requirements beyond what the request implies — flag gaps instead of guessing.
- Command output: covered commands print `log: <path>` plus an excerpt. If you need more, read that log (`grep`/`sed -n`/`tail`); never rerun a command just to see its output.
