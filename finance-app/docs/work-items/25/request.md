# Request

**Issue:** #25  
**Title:** Minimal pipeline workflows for small changes

## Original idea

Backlog B-31 (process, G-C3): minimal pipeline workflows in `orchestrate.sh` for small changes that skip the stages they do not need.

- UI bug fix: unit test, UI fix, E2E.
- Small backend bug fix: unit test, code fix, E2E.
- Neither runs the requirements, design or review stages.

## Why

- Today every work item runs all nine stages: `spec requirements_review design design_review unit_test dev reviewer e2e merge`.
- For a one-line fix such as B-30 (username in the top-left corner) or B-29 (remove the import function from the Accounts screen), the spec, design and review stages cost more than the fix itself.
- Without a short path, small fixes are either done by hand outside the pipeline or wait until there is time for a full run.

## Rough scope

- A way to choose a workflow per work item in `orchestrate.sh`.
- Short workflows made from the existing stages. No new agents.
- The input that replaces `requirements.md` and `design.md` for the agents that normally read them.
- Prerequisite checks, `--from` / `--stage`, state, and the handoff checklist work for short workflows too.

## Decisions (user, 2026-12-08)

- Selection: a `--workflow <name>` flag on `orchestrate.sh`, stored in the workflow state.
- Workflows: the full pipeline (default) and one `fix` workflow: `unit_test → dev → e2e → merge`. It covers both UI and backend fixes.
- Spec input: in `fix`, `request.md` is the spec and must have an "Acceptance criteria" section. No spec agent runs.

## Notes

- Related: B-22 (folder and branch naming) and B-23 (`skeleton` stage) change the same script. Keep them out of scope here.
