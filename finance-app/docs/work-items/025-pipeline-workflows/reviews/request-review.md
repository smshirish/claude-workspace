# Requirements Review (Simplicity Rebuttal)

**Issue:** #25  
**Status:** Closed — accepted changes applied to requirements.md

## Findings

### Keep
- FR-3 (workflow kept in state, and a mismatch stops the run): without it, a rerun without `--workflow` falls back to `full`. That run would then fail its prerequisites, or start a spec agent on a half-finished fix.
- FR-6 (manual dev fix continues at `e2e`): without it, the resume target is `reviewer`, which is not a `fix` stage. The run would end in a usage error.
- FR-5 (start actions at `unit_test`): these actions are tied to `START == spec` today, so without FR-5 a `fix` run would never push its branch or set the backlog row.
- One `fix` workflow, not separate UI and backend workflows: both run the same stages.

### Simplify / Remove (accepted — now in requirements.md)
- No stage-list configuration file. The two lists stay as arrays in the script, because a third workflow is not requested.
- No per-workflow budget or model settings. The stage settings are reused as they are.

### Gaps closed (accepted — now in requirements.md)
- The unit-test and E2E prompts name the design's "Test approach" section, which `fix` does not have. FR-4 now points them to the acceptance criteria in `request.md`, with screenshots only for UI criteria.
- requirements-agent writes `pipeline/REQUEST_<Feature>.md`. FR-4 now keeps today's copy to `request.md`.
- There is no test suite for `orchestrate.sh`, so the "full pipeline unchanged" criterion could not be checked. Added FR-9, a reusable test suite with a fake `claude` (user decision, 2026-12-08).

### Open questions / Clarifications
- None.

## Verdict

[ ] Approved as-is  
[x] Approved with simplifications (listed above and applied)
