# Work Item: 026 - Pipeline skeleton stage between unit_test and dev

**Status:** `Done`  
**Created:** 2026-12-08  
**Issue:** #26  
**Title:** Pipeline skeleton stage between unit_test and dev

**Backlog:** B-23 · **Goal:** G-C1

## 1. Objective

A new `skeleton` stage in `orchestrate.sh`, between `unit_test` and `dev`, in both workflows. unit-test-agent writes only tests and lists the production types they need; dev-agent creates those types as compile skeletons; the orchestrator checks both stages with `mvn`. unit-test-agent loses its create-only exception for `src/main/java`.

Out of scope:
- a new agent role (the stage runs dev-agent);
- a skeleton step inside the test-defect and code-review loops;
- changes to the `reviewer`, `e2e` and `merge` stages.

## 2. Context & Background

### Questions asked

- Fix workflow too? Yes (user, 2026-12-08).
- Skeletons in later loops? No; dev creates them (user, 2026-12-08).
- Model? A cheaper one than dev (user, 2026-12-08).
- Missing methods on existing classes and interfaces? Covered too, as additions only (user question, 2026-12-08).
- Sanity check that `missing-types.md` only lists really missing symbols and does not hide a real compile error? Yes, by the orchestrator (FR-3a; user, 2026-12-08).

## Requirements

**FR-1 Stage order**
- `full`: `spec requirements_review design design_review unit_test skeleton dev reviewer e2e merge`.
- `fix`: `unit_test skeleton dev e2e merge`.
- `skeleton` is optional (FR-4): with nothing listed, `dev` follows `unit_test` directly.
- `--from skeleton` and `--stage skeleton` work like any other stage.
- An item whose stored state was written before this change resumes on the new stage list (after `unit_test` comes `skeleton`).

**FR-2 unit_test writes tests only**
- unit-test-agent writes only under `src/test/java`, plus `pipeline/work-items/<id>/missing-types.md`.
- `missing-types.md` lists everything in production code the new tests reference that does not exist yet, in a fixed format the orchestrator can parse (exact syntax in the design):
  - **New types:** fully qualified name, kind (class, interface, record, enum), and the constructors, methods and constants the tests use, with their signatures.
  - **New members of existing types:** fully qualified name of the existing type, and each missing constructor, method or constant with its signature.
- When nothing is missing, the agent writes no file or an empty one.
- The unit_test prompt changes to match: compile errors for the listed symbols are expected; any other compile error is the agent's to fix before it reports PASS.
- The create-only exception for unit-test-agent in `src/main/java` is removed from the hook policy, the diff backstop, the settings and `testing.md`. A write there by unit-test-agent is denied.

**FR-3 unit_test check (orchestrator)**
- After the agent reports PASS, the orchestrator runs `mvn test` itself.
- With a non-empty `missing-types.md`: `mvn test` must fail (a compile error is expected), and the list must pass the sanity check (FR-3a).
- Without one: the tests must compile, and `mvn test` must fail.
- Otherwise the stage fails with a message that says which condition was not met.
- `missing-types.md` is committed with the stage's tests.

**FR-3a missing-types sanity check (orchestrator)**
- `missing-types.md` must explain the compile errors, and only those. The orchestrator compiles the tests (`mvn test-compile`) and checks:
  - **Every error is a missing symbol:** each javac error is of a kind a missing type or member causes (cannot find symbol, package does not exist, constructor or method cannot be applied to the given arguments), and names a type or member listed in the file. Any other error (syntax, incompatible types, a typo in an existing name, a wrong argument to an existing method) is a real compile issue in the tests.
  - **Every entry is really missing:** a listed new type has no source file in `src/main/java`; a listed existing type has one. Each listed new type, and each listed member of an existing type, is named by at least one compile error, so an entry for something that already exists is caught without parsing Java source. (Members of a new type cause no errors of their own and are not matched.)
  - **The file parses:** every entry follows the format.
- Any failure fails unit_test. The message and the handoff log name each unexplained error (file:line and javac message) and each wrong entry.
- Without `missing-types.md`, any compile error fails unit_test (FR-3).
- The check sees every compile error: javac's default limit of 100 errors must not hide any.

**FR-4 skeleton stage**
- Optional: it runs only when unit_test listed missing types. When `missing-types.md` is absent or empty, it is not run (no agent call, no commit, not marked complete) and `dev` follows `unit_test` directly, as before this change; `dev`'s prerequisite check accepts a completed `unit_test` with nothing listed.
- Otherwise dev-agent runs with a skeleton prompt: create exactly the listed new types, and add exactly the listed members to existing types, in `src/main/java`; method and constructor bodies only `throw new UnsupportedOperationException("not implemented")`; no logic; no Spring wiring beyond annotations named in the spec documents.
- A new method on an existing interface also gets a throwing implementation in each existing implementing class in `src/main/java`, so the code still compiles.
- The stage runs on a cheaper model than the dev stage, configured next to the other per-stage models.

**FR-5 skeleton check (orchestrator)**
- The stage's changes stay under `src/main/java` (apart from the stage's own pipeline artifacts) and only add: new files, or added lines in existing files. A deleted or changed line in an existing file, a deleted file, or a change anywhere else fails the stage.
- The orchestrator then runs `mvn test-compile`, which must pass, and `mvn test`, which must fail.
- Pass: commit `skeleton: compile skeletons for <Feature>`, mark the stage complete.
- `missing-types.md` describes only the current gap: the orchestrator removes it in the commit of the stage that closes the gap (skeleton, or the dev attempt after a loop), so a later loop starts from an empty list.

**FR-6 Later loops**
- The test-defect loop and the code-review loop stay as they are: unit-test-agent writes tests only; if those tests need new types or members, it adds them to `missing-types.md`, and the next dev attempt creates them.
- In those loops, when `missing-types.md` is non-empty after unit-test-agent's turn, the orchestrator runs the FR-3a check before dev starts; a failure stops the run like any loop failure. The FR-3 "must fail" rule does not apply there (a fixed test may already pass).
- The dev prompt names `missing-types.md` when it is non-empty.

**FR-7 Documents and tests**
- `docs/agentic-workflow.md`, `CLAUDE.md`, ADR-005's stage lists, `.claude/rules/testing.md` and `.claude/rules/dev.md` describe the new stage and file.
- `test-walls.sh` covers the removed exception (unit-test-agent denied in `src/main/java`).
- `test-orchestrate.sh` covers the stage order, the skip, the unit_test and skeleton checks, and resuming an older state; its golden prompts are refreshed.

## 3. Acceptance Criteria

- [ ] `full` and `fix` runs execute `skeleton` right after `unit_test` when unit_test listed missing types; `--from skeleton` and `--stage skeleton` are accepted.
- [ ] With no or an empty `missing-types.md`, `skeleton` is not run (no agent call, no commit) and `dev` runs right after `unit_test`; `--stage dev` after `--stage unit_test` is accepted.
- [ ] unit-test-agent writing `src/main/java/.../New.java` is denied by the hook and by the diff backstop (`test-walls.sh`).
- [ ] unit_test fails when the agent reports PASS but `mvn test` passes, or when `missing-types.md` is empty and the tests do not compile.
- [ ] unit_test fails, naming the error, when the tests have a compile error that `missing-types.md` does not explain (e.g. a syntax error, or a typo in an existing method's name), even if every missing type is listed.
- [ ] unit_test fails, naming the entry, when `missing-types.md` lists a type or member that already exists, an "existing" type that does not exist, or a line it cannot parse.
- [ ] skeleton may add new files and add lines to existing files in `src/main/java` (e.g. a missing method on an existing class).
- [ ] skeleton fails when it deletes or changes an existing line, deletes a file, touches a file outside `src/main/java`, when `mvn test-compile` fails, or when `mvn test` passes.
- [ ] skeleton runs on the configured cheaper model; dev keeps its model.
- [ ] A state file stopped after `unit_test` before this change resumes at `dev` (skeleton not needed: no `missing-types.md`).
- [ ] After skeleton passes, `missing-types.md` is gone from the branch.
- [ ] In the test-defect loop, a `missing-types.md` that fails FR-3a stops the run before dev starts.
- [ ] `test-orchestrate.sh`, `test-walls.sh`, `tools/ai/tests/test-status-wiring.sh` and `.claude/hooks/tests/test-runlog.sh` pass.

## 4. Constraints & Out of Scope

Not recorded separately; see Objective.

## Notes for agents

- Worked interactively, not by the pipeline: the change is under `.claude/`, which headless agents cannot write.

## Original request

### Original idea

Backlog B-23 (process, G-C1): a pipeline `skeleton` stage between `unit_test` and `dev`.

- unit-test-agent writes tests only and lists the missing types and signatures in `pipeline/work-items/<id>/missing-types.md`. A compile error is the expected red.
- dev-agent creates only those skeletons; method bodies throw `UnsupportedOperationException`.
- The orchestrator runs `mvn test` and requires: compile OK, new tests failing.
- Revert the create-only `src/main/java` exception for unit-test-agent (`policy.sh`, `role-guard.sh`, `stage-check.sh`, `test-walls.sh`, `testing.md`, settings).

### Why

- Since #20 (cf2f872) unit-test-agent may create new files in `src/main/java` so its tests compile. Test authoring and production code are then mixed in one role, and the wall that keeps tests and code apart has an exception.
- In #20 the unit_test stage failed once because the skeletons could not be written; the agent judged "fails for the expected reason" itself.
- G-C1 (reliable stages): each stage has fixed inputs and outputs and a check that passes or fails it.

### Decisions (user, 2026-12-08)

- Workflows: both `full` and `fix` get the stage: `… unit_test skeleton dev …`. When `missing-types.md` is absent or empty, the orchestrator skips the stage without an agent call.
- Later loops (dev reports a test defect; code review asks for more tests): no skeleton stage. Dev creates any types the new tests need in its next attempt.
- Model: the skeleton stage runs on a cheaper model than dev.
