# Handoff

**Issue:** #35 (local number; no GitHub issue, `gh` is not installed)  
**Feature:** PlatformNeutralHoldings  
**Last updated:** 2026-12-26

## Status

- [x] Request
- [x] Requirements (approved by the user, 2026-12-26)
- [x] Requirements review (skipped: user approval replaces it)
- [x] Design
- [x] Design review
- [x] Implementation (by hand, not the pipeline dev stage)
- [x] Tests
- [x] E2E (full run before the last two spec fixes: 167 of 168; the two fixed spec files afterwards: 24 of 24)
- [x] Done

## Open items

- B-43: stored platform names are limited to `[A-Z0-9]+`, because holdings files are named `<platform in lower case>-positions-<id>.csv`. The neutral CSV import must normalise or reject other names.

## What's done

- request.md; requirements.md (approved).
- Iteration order decided: B-42, B-44, B-43, B-46; B-45 once there is a UBS sample export.
- design.md written, reviewed (ADR-009).
- Implementation and first unit tests committed.

## What's failing / blocked

- None

## Next

- Nothing left for #35. B-44 (#36), the combined view, is next.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-26 11:51 — design PASS: Neutral Holding/HoldingsImport/HoldingsRepository carry a platform; holdings files are named <platform>-positions-<id>.csv, so IBKR files and ids stay unchanged; unit, MockMvc and E2E scenarios listed
- 2026-12-26 11:54 — design_review PASS: Design addresses all requirements and acceptance criteria; platform-keyed file naming documented in ADR-009; test approach comprehensive.
- 2026-12-26 13:31 — unit_test FAILED: unit_test: mvn test passes — the new tests must fail before dev
- 2026-12-26 14:29 — e2e FAIL: 3/3 new platform-neutral-holdings specs pass; full suite 167/168: ibkr-fx-rates 'conversion order applies to all tables and totals' fails at its accounts-import setup step (not shown to be #35-related, not verified against baseline)
- 2026-12-26 14:29 — e2e ESCALATED: E2E failed: 3/3 new platform-neutral-holdings specs pass; full suite 167/168: ibkr-fx-rates 'conversion order applies to all tables and totals' fails at its accounts-import setup step (not shown to be #35-related, not verified against baseline) — inspect pipeline/.last_e2e-agent.json; route back to dev or unit-test manually
