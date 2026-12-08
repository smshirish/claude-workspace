# Handoff

**Issue:** #32  
**Feature:** IbkrFxRates  
**Last updated:** 2026-12-08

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

Gaps in the request. "Req N" = number in `docs/work-items/32-ibkr-fx-rates/requirements.md`.

Items 1, 2, 4 and 7 are decided in `design.md` (as suggested; confirm in design review). Items 3 and 5 follow Req 9 and Out of scope.

1. Location of `FxRates.yaml`: **design** — `~/.finance-app/data/FxRates.yaml`, `finance.storage.fx-pairs-file`.
2. Missing/empty/malformed `FxRates.yaml`: **design** — missing or empty = no pairs; malformed = import rejected; broken `RATE` header rejected even with no pairs.
3. Older-dated rate in a later import: Req 9 keeps the newer stored rate.
4. Pair removed from `FxRates.yaml` after storing: **design** — stored rate still used for conversion.
5. Accounts table: no rate date shown (no FX column, Out of scope).
6. Open: `Date/Time` with a time component is rejected for configured pairs. Revisit only if IBKR output changes.
7. Non-CHF target pairs: **design** — stored, never used, no warning.

## What's done

- Requirements written and reviewed.
- Design written (`docs/work-items/32-ibkr-fx-rates/design.md`).

## What's failing / blocked

- Nothing.

## Next

- Design review.

## Notes

- `docs/ideas.md` I-12 is outdated: section name, columns and class names differ. It also limits rates to dates ≤ the positions Report Date; the request does not, so the requirements do not.
- Current code: `IbkrFlexQueryPlugin` reads only `POST` lines; `FxRates` holds currency → rate; `PortfolioApplicationService` loads it from `JsonFxRateConfigRepository`.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-08 19:45 — spec PASS: Requirements for IBKR FX rates written; 7 open items recorded in handoff.md
- 2026-12-08 19:45 — requirements_review PASS: Requirements approved as-is; well-scoped to request with appropriate defensive details and clear acceptance criteria.
- 2026-12-08 19:48 — design PASS: Design: RATE section parsed in IbkrFlexQueryPlugin for FxRates.yaml pairs, merged into ibkr-fx-rates.csv on confirm, overlaid on fx-rates.json in FxRates with rate date shown in Portfolio
