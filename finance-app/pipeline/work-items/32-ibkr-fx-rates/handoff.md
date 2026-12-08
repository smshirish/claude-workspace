# Handoff

**Issue:** #32  
**Feature:** IbkrFxRates  
**Last updated:** 2026-12-08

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

Gaps in the request. "Req N" = number in `docs/work-items/32-ibkr-fx-rates/requirements.md`.

1. Location of `FxRates.yaml` is not given. Suggestion: next to `fx-rates.json` (`~/.finance-app/data/`), path set in `application.yml`.
2. Missing, empty or malformed `FxRates.yaml` (including a bad pair entry) is not specified. Suggestion: missing or empty = no pairs, import as today; malformed = reject the import with an error. With no pairs, is a broken `RATE` header still rejected (Req 5 as written: yes)?
3. Older-dated rate in a later import: Req 9 keeps the newer stored rate (reading of "latest"). Confirm, as the alternative is "last import wins".
4. Pair removed from `FxRates.yaml` after its rate was stored: still used or ignored? Not specified.
5. Accounts table has no FX Rate column, so Req 13 shows no rate date there (conversion still applies). Confirm.
6. `Date/Time` format: Req 3 assumes `DD/MM/YYYY` only (sample). A Flex Query that adds a time would be rejected.
7. Pairs with a target other than `CHF` may be listed but are never used for conversion (Req 10). Confirm no warning is needed.

## What's done

- Requirements written.

## What's failing / blocked

- Nothing.

## Next

- Requirements review.

## Notes

- `docs/ideas.md` I-12 is outdated: section name, columns and class names differ. It also limits rates to dates ≤ the positions Report Date; the request does not, so the requirements do not.
- Current code: `IbkrFlexQueryPlugin` reads only `POST` lines; `FxRates` holds currency → rate; `PortfolioApplicationService` loads it from `JsonFxRateConfigRepository`.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-08 19:45 — spec PASS: Requirements for IBKR FX rates written; 7 open items recorded in handoff.md
- 2026-12-08 19:45 — requirements_review PASS: Requirements approved as-is; well-scoped to request with appropriate defensive details and clear acceptance criteria.
