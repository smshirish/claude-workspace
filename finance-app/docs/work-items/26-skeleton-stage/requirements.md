# Requirements: Pipeline skeleton stage between unit_test and dev

**Issue:** #26 · **Backlog:** B-23 · **Goal:** G-C1

## Scope

A new `skeleton` stage in `orchestrate.sh`, between `unit_test` and `dev`, in both workflows. unit-test-agent writes only tests and lists the production types they need; dev-agent creates those types as compile skeletons; the orchestrator checks both stages with `mvn`. unit-test-agent loses its create-only exception for `src/main/java`.

Out of scope:
- a new agent role (the stage runs dev-agent);
- a skeleton step inside the test-defect and code-review loops;
- changes to the `reviewer`, `e2e` and `merge` stages.

## Functional requirements

**FR-1 Stage order**
- `full`: `spec requirements_review design design_review unit_test skeleton dev reviewer e2e merge`.
- `fix`: `unit_test skeleton dev e2e merge`.
- `--from skeleton` and `--stage skeleton` work like any other stage.
- An item whose stored state was written before this change resumes on the new stage list (after `unit_test` comes `skeleton`).

**FR-2 unit_test writes tests only**
- unit-test-agent writes only under `src/test/java`, plus `pipeline/work-items/<id>/missing-types.md`.
- `missing-types.md` lists everything in production code the new tests reference that does not exist yet, in two sections:
  - **New types:** fully qualified name, kind (class, interface, record, enum), and the constructors, methods and constants the tests use, with their signatures.
  - **New members of existing types:** fully qualified name of the existing type, and each missing constructor, method or constant with its signature.
- When nothing is missing, the agent writes no file or an empty one.
- The create-only exception for unit-test-agent in `src/main/java` is removed from the hook policy, the diff backstop, the settings and `testing.md`. A write there by unit-test-agent is denied.

**FR-3 unit_test check (orchestrator)**
- After the agent reports PASS, the orchestrator runs `mvn test` itself.
- With a non-empty `missing-types.md`: `mvn test` must fail (a compile error is expected).
- Without one: the tests must compile, and `mvn test` must fail.
- Otherwise the stage fails with a message that says which condition was not met.
- `missing-types.md` is committed with the stage's tests.

**FR-4 skeleton stage**
- Skipped without an agent call when `missing-types.md` is absent or empty; the handoff log says so and the stage counts as complete.
- Otherwise dev-agent runs with a skeleton prompt: create exactly the listed new types, and add exactly the listed members to existing types, in `src/main/java`; method and constructor bodies only `throw new UnsupportedOperationException("not implemented")`; no logic; no Spring wiring beyond annotations named in the spec documents.
- A new method on an existing interface also gets a throwing implementation in each existing implementing class in `src/main/java`, so the code still compiles.
- The stage runs on a cheaper model than the dev stage, configured next to the other per-stage models.

**FR-5 skeleton check (orchestrator)**
- The stage's changes stay under `src/main/java` (apart from the stage's own pipeline artifacts) and only add: new files, or added lines in existing files. A deleted or changed line in an existing file, a deleted file, or a change anywhere else fails the stage.
- The orchestrator then runs `mvn test-compile`, which must pass, and `mvn test`, which must fail.
- Pass: commit `skeleton: compile skeletons for <Feature>`, mark the stage complete.

**FR-6 Later loops**
- The test-defect loop and the code-review loop stay as they are: unit-test-agent writes tests only; if those tests need new types or members, it adds them to `missing-types.md`, and the next dev attempt creates them.
- The dev prompt names `missing-types.md` when it is non-empty.

**FR-7 Documents and tests**
- `docs/agentic-workflow.md`, `CLAUDE.md`, ADR-0005's stage lists, `.claude/rules/testing.md` and `.claude/rules/dev.md` describe the new stage and file.
- `test-walls.sh` covers the removed exception (unit-test-agent denied in `src/main/java`).
- `test-orchestrate.sh` covers the stage order, the skip, the unit_test and skeleton checks, and resuming an older state; its golden prompts are refreshed.

## Acceptance criteria

- [ ] `full` and `fix` runs execute `skeleton` right after `unit_test`; `--from skeleton` and `--stage skeleton` are accepted.
- [ ] With no or an empty `missing-types.md`, `skeleton` makes no agent call, logs the skip and is marked complete.
- [ ] unit-test-agent writing `src/main/java/.../New.java` is denied by the hook and by the diff backstop (`test-walls.sh`).
- [ ] unit_test fails when the agent reports PASS but `mvn test` passes, or when `missing-types.md` is empty and the tests do not compile.
- [ ] skeleton may add new files and add lines to existing files in `src/main/java` (e.g. a missing method on an existing class).
- [ ] skeleton fails when it deletes or changes an existing line, deletes a file, touches a file outside `src/main/java`, when `mvn test-compile` fails, or when `mvn test` passes.
- [ ] skeleton runs on the configured cheaper model; dev keeps its model.
- [ ] A state file stopped after `unit_test` before this change resumes at `skeleton`.
- [ ] `test-orchestrate.sh`, `test-walls.sh`, `tools/ai/tests/test-status-wiring.sh` and `.claude/hooks/tests/test-runlog.sh` pass.

## Questions asked

- Fix workflow too? Yes (user, 2026-12-08).
- Skeletons in later loops? No; dev creates them (user, 2026-12-08).
- Model? A cheaper one than dev (user, 2026-12-08).
- Missing methods on existing classes and interfaces? Covered too, as additions only (user question, 2026-12-08).

## Notes for agents

- Worked interactively, not by the pipeline: the change is under `.claude/`, which headless agents cannot write.
