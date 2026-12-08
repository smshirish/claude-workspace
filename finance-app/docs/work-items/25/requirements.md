# Requirements: Minimal pipeline workflows for small changes

**Issue:** #25 · **Backlog:** B-31 · **Goal:** G-C3

## Scope

`orchestrate.sh` can run a work item through a short `fix` workflow, `unit_test → dev → e2e → merge`, instead of all nine stages. In `fix`, `request.md` is the only spec. The full pipeline stays the default and does not change.

Out of scope:
- new agents or stages, including B-23's `skeleton` stage;
- folder and branch naming (B-22);
- further workflows beyond `full` and `fix`.

## Functional requirements

**FR-1 Workflow option**
- `orchestrate.sh` accepts `--workflow <name>`, where `<name>` is `full` (the default) or `fix`.
- An unknown name is a usage error (exit 64) that lists the valid names.
- The usage line and the header comment list the option.

**FR-2 Stages per workflow**
- `full`: `spec requirements_review design design_review unit_test dev reviewer e2e merge`, as today.
- `fix`: `unit_test dev e2e merge`.
- `--from` and `--stage` accept only stages of the selected workflow. Any other stage is a usage error that lists the workflow's stages.
- Picking the next stage, the prerequisite check, and resuming from state all follow the selected workflow's stage list.

**FR-3 Workflow kept in state**
- `workflow-state.json` gets a `workflow` field.
- A later run without `--workflow` uses the stored workflow.
- A state file without the field counts as `full`.
- When `--workflow` differs from the stored workflow of an unfinished run, the orchestrator stops with an error that names both workflows, unless `--force` is given.

**FR-4 Request as spec (`fix`)**
- In `fix`, the agents get `request.md` as their spec in place of `requirements.md` and `design.md`: unit-test, dev and E2E, and the dev-reported test-defect fix.
- The prompts in `fix` point to the acceptance criteria in `request.md`, not to a design "Test approach" section.
  - The E2E prompt asks for screenshot states only for criteria that describe a UI state.
- `pipeline/REQUEST_<Feature>.md` (from requirements-agent) is accepted and copied to `request.md`, as today.
- Pre-flight in `fix` fails (exit 4) when `request.md` is missing or has no `## Acceptance criteria` section with at least one item.
- Pre-flight stays free: no agent call.

**FR-5 Start of a `fix` run**
- The start actions that `full` does at `spec` happen at the first stage of `fix` (`unit_test`) when a run starts there:
  - backlog and features rows go to in-progress;
  - the request and handoff are committed;
  - the branch is pushed.
- A run that resumes later in the workflow does not repeat them, as today.

**FR-6 Manual dev fix (`fix`)**
- After an escalated or failed `dev` stage that a human fixed and committed, `full` continues at `reviewer`. `fix` continues at `e2e`.

**FR-7 Documents and status**
- `fix` does not require or create `requirements.md`, `design.md` or the review files.
- When no state file exists, "resume after the last document written" (from `design.md` or `requirements.md`) applies to `full` only.
- The merge stage sets the backlog and features rows to done, as in `full`.
- The handoff pipeline log records the workflow when the run starts.

**FR-8 Documentation**
- These describe the `fix` workflow: when to use it, the command, and that `request.md` needs acceptance criteria.
  - `docs/agentic-workflow.md`
  - the pipeline section of `finance-app/CLAUDE.md`
  - `templates/request.md`, which gets an optional "Acceptance criteria" section

**FR-9 Orchestrator test suite**
- `.claude/orchestration/tests/test-orchestrate.sh` tests `orchestrate.sh` without spending tokens:
  - a fake `claude` on `PATH` writes the `result.json` each scenario needs and records the stage and prompt it was called with;
  - each scenario runs in a temporary git repo with a local bare `origin` and `claude-101`;
  - the real script is run; `mvn` and other tools that stages call are faked where needed.
- Covered, for `full` and `fix`:
  - stage order, `--from`, `--stage`, the prerequisite check and resuming from state;
  - pre-flight failures;
  - the start commit and push;
  - the manual dev-fix path;
  - escalation and failure exit codes;
  - the merge into `claude-101`.
- Tests live in their own folder, `.claude/orchestration/tests/`, with fixtures under `tests/fixtures/`; nothing test-only sits next to `orchestrate.sh` (user decision, 2026-12-08).
- It prints one line per case, a pass/fail summary, and exits non-zero on any failure, like `test-walls.sh`.
- `docs/agentic-workflow.md` tells future sessions to run it after any change to `orchestrate.sh`.

## Acceptance criteria

- [ ] `orchestrate.sh X --item N --workflow fix` on a work item with a valid `request.md` runs `unit_test`, `dev`, `e2e` and `merge`, in that order, and no other stage.
- [ ] Without `--workflow`, the stage order, prompts and state are the same as today (checked by `test-orchestrate.sh`). `test-walls.sh` and `tools/ai/test-status-wiring.sh` still pass.
- [ ] `--workflow foo` exits 64 and lists `full fix`.
- [ ] `--workflow fix --stage design` exits 64 and lists `unit_test dev e2e merge`.
- [ ] `fix` with no `request.md`, or with a `request.md` that has no acceptance criteria, exits 4 at pre-flight and starts no agent.
- [ ] The unit-test, dev and E2E prompts in `fix` name `request.md` and do not name `requirements.md` or `design.md`.
- [ ] After a `fix` run fails at `dev`, a rerun without `--workflow` resumes the `fix` workflow at `dev`.
- [ ] A rerun with `--workflow full` on that unfinished `fix` run exits with an error, unless `--force` is given.
- [ ] A `fix` run that starts fresh sets the backlog row to in-progress, commits the request and handoff, and pushes the branch before `unit_test`.
- [ ] After a manual fix of an escalated `dev` stage, a `fix` run continues at `e2e`.
- [ ] `test-orchestrate.sh` passes and covers every FR-9 bullet for both workflows. It runs in under a minute with no network access beyond the local bare repo.
- [ ] A legacy state file without a `workflow` field is read as `full`.

## Questions asked

- How is a workflow chosen? → `--workflow` flag, stored in state.
- Which short workflows? → One: `fix` = unit_test → dev → e2e → merge.
- What spec do agents read in `fix`? → `request.md` with acceptance criteria; checked at pre-flight.
- Build reusable tests for `orchestrate.sh`? → Yes, in this work item (FR-9).

## Notes for agents

This is the live requirements document and the single source of truth. Status and open items are in `pipeline/work-items/25/handoff.md`.
