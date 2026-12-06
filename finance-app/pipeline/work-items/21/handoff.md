# Handoff

**Issue:** #21  
**Feature:** 21-trade-import  
**Last updated:** 2026-12-06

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

- Should trades parsed by the IBKR Activity Statement Portfolio plugin also feed the Trades dataset? Requirements assume no (out of scope, per request). Needs a decision. Consequence of the current design: after #21, Activity Statement trades are still saved in `ibkr-trades-<date>.csv` but no longer shown in Realised P&L (it reads only `trades.csv`).
- Settled in design: trades were stored per snapshot (`ibkr-trades-<date>.csv`); the new dataset is `<ibkr-data-dir>/trades.csv`. Legacy per-snapshot trade files are left on disk, unread, not migrated. Human to confirm this is acceptable.
- Settled in design: as-of date / date range use the file's DateTime as written (no timezone conversion).
- E2E: `portfolio.spec.ts` must seed trades via a Trades import (and clean `trades.csv`), otherwise its Realised P&L tests fail. The E2E agent may edit that spec's setup only.

## What's done

- Requirements written: `docs/work-items/21/requirements.md`.
- Design written: `docs/work-items/21/design.md`.

## What's failing / blocked

- None.

## Next

- Design review.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-06 19:47 — work item started on feature/21-trade-import
- 2026-12-06 19:49 — spec PASS: Requirements for 21-trade-import written (15 requirements, acceptance criteria); handoff updated with 3 open items
- 2026-12-06 19:51 — requirements_review PASS: Approved with simplification: removed implementation-detail assumption from requirement 14; scope matches request; acceptance criteria thorough.
- 2026-12-06 19:54 — design PASS: Design for 21-trade-import: TRADES data type, IbkrFlexTradesPlugin, TradesImportTarget, TradeRepository (trades.csv); Realised P&L reads Trades dataset; unit/MockMvc/E2E + screenshot plan
- 2026-12-06 19:56 — design_review PASS: Design approved as-is. All requirements addressed, test approach comprehensive. ADR-0002 created for trades dataset independence decision.
