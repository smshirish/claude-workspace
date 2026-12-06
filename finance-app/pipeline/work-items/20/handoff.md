# Handoff

**Issue:** #20  
**Feature:** 20-gui-import  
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

- None

## What's done

- Request written (`docs/work-items/20/request.md`).
- Requirements written (`docs/work-items/20/requirements.md`).

## What's failing / blocked

- None

## Next

- Requirements review (spec agent, `doc-review.md` rules).

## Notes

The two sample CSV files used in acceptance criteria are already in the repo:
- `e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv` — IBKR Flex Query format (18 POST rows, date 04/12/2026)
- `e2e/data/portfolio_ibkr_valid_2026-11-30.csv` — IBKR Activity Statement format (5 rows)

Invalid-file fixtures for error-case ACs are under `e2e/data/portfolio_ibkr_invalid_*.csv`.

The existing per-page CSV upload on the Portfolio page must be located and removed as part of implementation.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-06 14:32 — work item started on feature/20-gui-import
- 2026-12-06 14:34 — spec PASS: Requirements and handoff written for 20-gui-import: Import page with two CSV plugins (IBKR Flex Query, IBKR Activity Statement), preview/validate/confirm workflow, plugin registry architecture, 18 numbered requirements and 12 ACs.
- 2026-12-06 14:35 — work item started on feature/20-gui-import
- 2026-12-06 14:35 — spec PASS: Requirements and handoff for 20-gui-import verified against sample files: Import page, two CSV format plugins, preview/validate/confirm, 18 requirements and acceptance criteria.
