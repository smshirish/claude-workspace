# Handoff

**Issue:** #13  
**Feature:** Portfolio  
**Last updated:** 2026-12-05

## Status

- [x] Request
- [x] Requirements
- [ ] Requirements review
- [x] Design
- [ ] Design review
- [x] Implementation (review round 1 fix applied, not yet re-reviewed)
- [x] Tests (unit; all pass)
- [ ] E2E
- [ ] Done

## Open items

- **[BLOCKER — IBKR CSV columns]** Exact Flex Query CSV column names and multi-section structure must be confirmed from a sample export before `OpenCsvIbkrFlexQueryParser` can be finalised. The design documents the expected format; the dev agent must verify against a real export and adjust the parser's column map accordingly. If the structure differs materially, update `design.md` and record an ADR.

## What's done

- Request written (requirements interview stage).
- `requirements.md` written: 14 requirements, 15 acceptance criteria.
- `design.md` written: full component list, data flow, test approach (unit, MockMvc, E2E with screenshot plan), risks.

- Unit tests (`ea3b0cc`, defect fix `e901c3e`), implementation (`af9f9ec`), review round 1 REQUEST_CHANGES (`096b326`), tests for review feedback (`8257b2a`).
- Dev fix for review round 1 (error collection in `parsePositions`, CSV quoting via OpenCSV in `CsvFileIbkrSnapshotRepository`) — committed by hand after the pipeline stopped; `mvn test` passes.

## What's failing / blocked

- IBKR CSV column names are unconfirmed (see open items above). The pipeline can proceed through unit-test and dev stages using the column names documented in `design.md`; the parser must be written to look up columns by name so a mismatch surfaces a schema error rather than silent data corruption.

## Next

**Paused 2026-12-05 22:09 UTC** — pipeline hit the per-feature budget ($10.39 > $10) after the round-1 dev fix. Resume at review round 2, with a higher cap (spend is summed over `cost.md`):

    MAX_COST_USD=20 .claude/orchestration/orchestrate.sh Portfolio --item 13 --from reviewer

Remaining: review (up to 3 rounds), then E2E.

Original plan (superseded by the above):
- Requirements review agent: review `requirements.md` against `request.md`.
- Design review agent: review `design.md`; extract any load-bearing decisions to `docs/adr/` (especially the IBKR CSV parsing strategy and snapshot file-naming convention).
- Unit Test agent: write stubs and tests per `design.md § Test approach`.
- Dev agent: implement per `design.md`.

## Notes

- `SnapshotAwareAccountRepository` needs a new `findLatestPerAccount()` method (see `design.md § Risks`). The dev agent must add it to the port interface and implement it in `CsvFileAccountRepository`.
- The FX config file (`~/.finance-app/data/fx-rates.json`) does not exist in the repo; `DataInitializer` or setup docs should be updated to note it must be created by the user.
- No ADRs have been written for this feature yet. The design review agent should evaluate whether the IBKR CSV parsing strategy and snapshot naming convention warrant ADRs.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-05 17:37 — spec PASS: Requirements (14 req, 15 AC) and design (components, data flow, test approach) written for Portfolio MVP; one open item flagged: IBKR CSV column names need confirmation from a sample export.
- 2026-12-05 21:14 — unit_test PASS: 21 new tests written (IDs: T.FX1-2, T.SVC1-3, T.PARSER1-5, T.FXREPO1-2, T.IBREPO1-3, T.WEB1-6); 18 fail for expected reasons (UnsupportedOperationException from stubs or HTTP 404 for missing routes); 3 pass as pre-production invariants (FxRates domain logic and unauthenticated security redirect); no compile errors; all 151 pre-existing tests pass
- 2026-12-05 21:52 — dev PASS (attempt 1): All portfolio tests pass; production implementation complete with PortfolioApplicationService, PortfolioController, OpenCsvIbkrFlexQueryParser, CsvFileIbkrSnapshotRepository, JsonFxRateConfigRepository, and portfolio.html.
- 2026-12-05 21:54 — reviewer round 1: FAIL — REQUEST_CHANGES: Critical issue in position row error handling violates Requirement 13 (error collection contract); two deferred issues (CSV quoting, test coverage gaps)
- 2026-12-05 22:09 — reviewer ESCALATED: budget exceeded: $10.386923 spent on Portfolio > MAX_COST_USD=$10 — escalating to human. See work-items/13/cost.md
- 2026-12-06 07:50 — reviewer round 1: FAIL — REQUEST_CHANGES: Critical issue in trade row parsing—numeric fields T.Price, Proceeds, Comm/Fee, FIFO Realized P&L must use decimalChecked() to collect errors per Requirement 13 (position parsing fix applied; test coverage and CSV persistence improved)
- 2026-12-06 08:03 — reviewer round 2: PASS — APPROVE — Round 1 and Round 2 REQUEST_CHANGES resolved; trade row parsing fixed to use decimalChecked() for all numeric fields per Requirement 13; all requirements met.
- 2026-12-06 08:13 — e2e PASS: 24/24 passed
- 2026-12-06 08:13 — pipeline done on feature/Portfolio — ready for human merge
