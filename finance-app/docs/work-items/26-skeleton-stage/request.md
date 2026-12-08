# Request

**Issue:** #26  
**Title:** Pipeline skeleton stage between unit_test and dev

## Original idea

Backlog B-23 (process, G-C1): a pipeline `skeleton` stage between `unit_test` and `dev`.

- unit-test-agent writes tests only and lists the missing types and signatures in `pipeline/work-items/<id>/missing-types.md`. A compile error is the expected red.
- dev-agent creates only those skeletons; method bodies throw `UnsupportedOperationException`.
- The orchestrator runs `mvn test` and requires: compile OK, new tests failing.
- Revert the create-only `src/main/java` exception for unit-test-agent (`policy.sh`, `role-guard.sh`, `stage-check.sh`, `test-walls.sh`, `testing.md`, settings).

## Why

- Since #20 (cf2f872) unit-test-agent may create new files in `src/main/java` so its tests compile. Test authoring and production code are then mixed in one role, and the wall that keeps tests and code apart has an exception.
- In #20 the unit_test stage failed once because the skeletons could not be written; the agent judged "fails for the expected reason" itself.
- G-C1 (reliable stages): each stage has fixed inputs and outputs and a check that passes or fails it.

## Decisions (user, 2026-12-08)

- Workflows: both `full` and `fix` get the stage: `… unit_test skeleton dev …`. When `missing-types.md` is absent or empty, the orchestrator skips the stage without an agent call.
- Later loops (dev reports a test defect; code review asks for more tests): no skeleton stage. Dev creates any types the new tests need in its next attempt.
- Model: the skeleton stage runs on a cheaper model than dev.
