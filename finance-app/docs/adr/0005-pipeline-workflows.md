# ADR-0005: Pipeline workflows are named stage lists; `fix` uses the request as its spec

**Status:** Accepted  
**Date:** 2026-12-08  
**Related work item:** #25

## Context

`orchestrate.sh` ran every work item through all nine stages. For a small bug fix, the spec, design and review stages cost more than the fix. Options considered:
- a separate script for small changes;
- a skip list per run;
- named workflows inside the orchestrator.

## Decision

We will define workflows as named stage lists in `orchestrate.sh`:
- `full`, the default, is all stages (ten since #26 added `skeleton`);
- `fix` is `unit_test skeleton dev e2e merge` (skeleton added by #26, ADR-0006).

A run's workflow is chosen with `--workflow` and stored in `workflow-state.json`. A rerun keeps the stored workflow, and a conflicting `--workflow` is refused unless `--force` is given.

In `fix`, `request.md` is the only spec. It must have an `## Acceptance criteria` section, which pre-flight checks before any agent runs. The agents' prompts point to those criteria instead of `requirements.md`, `design.md` and the design's "Test approach".

## Consequences

- Positive:
  - Small fixes go through the pipeline with tests, E2E and the merge step, at a fraction of the cost.
  - New stages (for example B-23's `skeleton`) are added to a workflow's list, not to scattered conditions.
- Negative / trade-offs:
  - In `fix` there is no requirements, design or code review. Quality rests on the request's criteria, the tests and E2E.
  - A change that needs a design decision must use `full`.
- Neutral:
  - Stage functions are shared by all workflows. Only the prompt wording that names the spec differs.
