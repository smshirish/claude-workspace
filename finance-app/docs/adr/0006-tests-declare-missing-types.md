# ADR-0006: unit-test-agent writes tests only; it declares missing production types for a skeleton stage

**Status:** Accepted  
**Date:** 2026-12-08  
**Related work item:** #26

## Context

Tests written before the code often use production types that do not exist yet. Since #20 (cf2f872), unit-test-agent created those types itself as compile skeletons in `src/main/java`, through a create-only exception in the hook policy, the diff backstop and its settings. That mixed the test and production roles (G-C1). It also left "the tests fail for the expected reason" to the agent's own judgement.

Options considered:
- keep the exception;
- a new skeleton agent role, with its own walls;
- tests declare what is missing, and dev-agent creates it in a separate stage that the orchestrator checks.

## Decision

We will:
- Remove unit-test-agent's create-only exception. It writes only `src/test/java`, plus `pipeline/work-items/<id>/missing-types.md`, which lists new types and new members of existing types in a fixed format.
- Have the orchestrator check that list against javac's errors (`tools/ai/missing_types.py`). Every compile error must be a listed missing symbol, and every listed type or existing-type member must cause an error.
- Add a `skeleton` stage after `unit_test` in every workflow:
  - It runs dev-agent on a cheaper model.
  - It may only add files or lines under `src/main/java`.
  - It must leave the tests compiling and failing.
  - It is skipped when nothing is missing.
- Delete the list in the commit that closes the gap. In later loops, unit-test-agent can refill it, and the next dev turn creates the entries.

## Consequences

- Positive:
  - Each role writes only its own tree.
  - "Fails for the right reason" becomes a mechanical check.
  - A typo in a test can no longer turn into a stub for a production method that should not exist.
- Negative / trade-offs:
  - One more stage, and one more agent call when types are missing.
  - The checker depends on javac's English message texts and Maven's log layout.
  - `pom.xml` raises javac's error limit (`-Xmaxerrs`).
- Neutral: no new agent role or settings file. The skeleton stage reuses dev-agent's walls.
