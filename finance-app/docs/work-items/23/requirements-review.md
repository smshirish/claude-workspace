# Requirements review: #23

**Date:** 2026-12-08 · **Verdict:** APPROVE with changes (applied to `requirements.md`)

## Changes applied

1. **Status column position:** decided last in the table (smallest diff to existing rows); open item closed.
2. **Feature title source** was undefined ("the work item's title"): now the `**Title:**` line of `request.md`, which every work item has.
3. **Missing backlog row** in the features script was unspecified: now an error with no change (pre-flight FR-6 already catches it in the pipeline; this covers manual use).
4. **AC 5–6** named an "orchestrator test harness" that does not exist: now a scratch clone with no paid agent runs; the method goes in the design.

## Considered, not changed

- **One script instead of two** (fold features into `reorder_backlog.py`): rejected. The backlog script is already shipped and tested; a separate features script keeps each small. The orchestrator makes two calls per transition.
- **Setting `done` at merge** instead of after E2E: user decision 3 (request.md).
- **features.md rows for process items:** user decision 4.

## Scope check

- No requirement beyond the request and decisions. Folder naming stays out (B-22).
