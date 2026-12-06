# Handoff

**Issue:** #21  
**Feature:** 21-trade-import  
**Last updated:** 2026-12-06

## Status

- [x] Request
- [x] Requirements
- [ ] Requirements review
- [ ] Design
- [ ] Design review
- [ ] Implementation
- [ ] Tests
- [ ] E2E
- [ ] Done

## Open items

- Should trades parsed by the IBKR Activity Statement Portfolio plugin also feed the Trades dataset? Requirements assume no (out of scope, per request). Needs a decision.
- Where trades are stored today (inside Portfolio snapshots or separately), and how existing stored trades are migrated or dropped when Realised P&L switches to the new dataset: for design to settle. Requirement 14 only fixes the behaviour.
- The latest-trade date is taken from the file's DateTime as written (no timezone conversion). Confirm in design.

## What's done

- Requirements written: `docs/work-items/21/requirements.md`.

## What's failing / blocked

- None.

## Next

- Requirements review, then design.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-06 19:47 — work item started on feature/21-trade-import
- 2026-12-06 19:49 — spec PASS: Requirements for 21-trade-import written (15 requirements, acceptance criteria); handoff updated with 3 open items
- 2026-12-06 19:51 — requirements_review PASS: Approved with simplification: removed implementation-detail assumption from requirement 14; scope matches request; acceptance criteria thorough.
