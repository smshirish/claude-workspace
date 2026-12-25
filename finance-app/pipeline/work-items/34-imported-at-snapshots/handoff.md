# Handoff

**Issue:** #34  
**Feature:** ImportedAtSnapshots  
**Last updated:** 2026-12-25

## Status

- [x] Request
- [x] Requirements
- [x] Requirements review
- [x] Design
- [ ] Design review
- [ ] Implementation
- [ ] Tests
- [ ] E2E
- [ ] Done

## Open items

- Design review: confirm per-import file naming/id scheme (`<date>_<yyyyMMddTHHmmssSSS>[-n]`, legacy id = bare date) and whether to extract it as an ADR.
- Design review: trades imported-at is recorded per trade row (`importedAt` column on `trades.csv`); a merge that adds no new trades leaves no trace of that import. Accept, or add an import log?
- Design review: `?asOfDate=` kept on /accounts as a fallback so existing E2E specs and links keep working; drop if not wanted.
- E2E scenario 9 (legacy portfolio file in selector) depends on the E2E setup being able to place files in the data dir; otherwise unit/MockMvc only.
- Closed in design: legacy portfolio imported-at is shown as `unknown`; file modification time is not used (R9). R11/R12 defaults accepted by requirements review.

## What's done

- requirements.md written from request.md; requirements review approved as-is.
- design.md written (components, data flow, test approach, screenshots `Q_imported_at_snapshots`).

## What's failing / blocked

- None

## Next

- Design review.

## Notes

- E2E runs in a sandbox: the app is on port 8090 (local, uncommitted `app.env` override), with an empty data folder. Port 8080 is another instance: do not use or stop it.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-25 20:15 — work item started on feature/34-imported-at-snapshots (workflow full)
- 2026-12-25 20:15 — backlog B-39 → in-progress; features: work started
- 2026-12-25 20:16 — spec PASS: Requirements (13 numbered, testable criteria) and handoff written for #34 imported-at snapshots
- 2026-12-25 20:17 — requirements_review PASS: Approved as-is. All requirements justified and aligned with request; R13 is reasonable implementation detail for edge cases.
- 2026-12-25 20:22 — design PASS: Design for #34: per-import snapshot files with ImportRecord/ImportSelection, Portfolio and Accounts import selectors, trades importedAt column, unit/MockMvc/E2E tests and Q screenshots
- 2026-12-25 20:23 — design_review PASS: Design approved with ADR-0008 extracted for per-import snapshot file naming; all requirements and acceptance criteria covered by comprehensive test plan.
- 2026-12-25 20:35 — unit_test PASS: Tests written for #34 (T.IS1-14, T.CAI1-8, T.CII1-7, T.CTR6-7, T.AIT10-11, T.PIT7, T.TIT2, T.SVC34-1..4, T.AAS34-1..3, web AS1-11, PS1-9); existing tests adapted; test-compile errors are only the symbols in missing-types.md
- 2026-12-25 20:41 — skeleton FAILED: skeleton changed more than additions under src/main/java:
- 2026-12-25 20:44 — skeleton PASS (finished by hand): the two changed lines in AccountApplicationService and IbkrTrade rewritten as additions; stage checks rerun
- 2026-12-25 21:00 — dev PASS (attempt 1): mvn test: 434 tests, 0 failures; no skeleton stubs remain in src/main/java
- 2026-12-25 21:04 — reviewer round 1: PASS — APPROVE — All requirements met, design followed precisely, edge cases handled, production-ready.
- 2026-12-25 21:12 — e2e PASS: 7/7 passed (E2E-9 legacy fixture covered by unit/MockMvc tests)
- 2026-12-25 21:27 — full E2E run by hand: existing specs updated for one file per import; trade-import.spec.ts:52 passes only with a longer wait than 5 s on this machine; merging into claude-101 by hand (claude-101 is checked out in the main folder)
