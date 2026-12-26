# Handoff

**Issue:** #35 (local number; no GitHub issue, `gh` is not installed)  
**Feature:** PlatformNeutralHoldings  
**Last updated:** 2026-12-26

## Status

- [x] Request
- [x] Requirements (approved by the user, 2026-12-26)
- [x] Requirements review (skipped: user approval replaces it)
- [x] Design
- [ ] Design review
- [ ] Implementation
- [ ] Tests
- [ ] E2E
- [ ] Done

## Open items

- E2E must not run against port 8080 or `~/.finance-app/data` (the user's live app and real data): use another port and an empty data folder.
- B-43: stored platform names are limited to `[A-Z0-9]+`, because holdings files are named `<platform in lower case>-positions-<id>.csv`. The neutral CSV import must normalise or reject other names.
- Design review: consider an ADR for the platform-keyed holdings file names.

## What's done

- request.md; requirements.md (approved).
- Iteration order decided: B-42, B-44, B-43, B-46; B-45 once there is a UBS sample export.
- design.md written (2026-12-26).

## What's failing / blocked

- None

## Next

- Design review.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-26 11:51 — design PASS: Neutral Holding/HoldingsImport/HoldingsRepository carry a platform; holdings files are named <platform>-positions-<id>.csv, so IBKR files and ids stay unchanged; unit, MockMvc and E2E scenarios listed
- 2026-12-26 11:54 — design_review PASS: Design addresses all requirements and acceptance criteria; platform-keyed file naming documented in ADR-0009; test approach comprehensive.
