# Design Review

**Issue:** #25  
**Status:** Closed — accepted changes applied to design.md

## Alignment with requirements

Every FR maps to a component:
- FR-1, FR-2: workflow table, arguments, validation.
- FR-3: resolution and state.
- FR-4: spec variables and pre-flight.
- FR-5: `start_publish` at `STAGES[0]`.
- FR-6: the stage after `dev`.
- FR-7: document resume only in `full`; the handoff start line.
- FR-8: Documentation.
- FR-9: `tests/test-orchestrate.sh`.

Every acceptance criterion maps to at least one test case in the Test approach table.

## Simplicity

- Kept: one table of named stage lists, with no per-workflow branches inside the stage functions. Only the four prompt variables differ.
- Kept: workflow resolution before `load_state`, so a usage error writes nothing.
- Kept: `test-status-wiring.sh` unchanged. Merging it into the new suite is not needed for this item. Moving the existing test scripts into `tests/` folders is backlog B-33.

## Correctness / completeness — accepted changes (applied)

1. **Fake result path:** the spec and design prompts say "write $RESULT_FILE" in lowercase. So parsing `Write <path> as` would miss them. The fake now writes to `pipeline/work-items/$RUNLOG_WORK_ITEM/result.json`, using the variable `run_agent` already exports.
2. **Request resolution in `fix`:** the pre-flight request check ran only for `spec`. In `fix`, pre-flight now always resolves the request. A request that exists only as `pipeline/REQUEST_<F>.md` is accepted only at the first stage, where it is copied. Later starts need `request.md`, because the prompts name it.
3. **Golden prompts:** the design now says how the fixture is captured and normalised (feature, item and paths as placeholders). It adds `CAPTURE=1` for deliberate prompt changes, with the fixture's diff reviewed in the commit.

## ADRs

- Extracted [ADR-005](../../../adrs/005-pipeline-workflows.md): workflows are named stage lists, and `fix` uses the request's acceptance criteria as its spec. It is hard to reverse once B-23 and later stages build on it, and a future agent would otherwise look for `requirements.md` in a `fix` item.

## Open questions

- None.

## Verdict

Approved with changes (listed above and applied).
