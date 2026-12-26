# Handoff

**Issue:** #20  
**Feature:** 20-gui-import  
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

1. **Trades in the Activity Statement format (R9).** R9 says only `"Open Positions","Data"` rows are read. However, the current parser also reads `Trades`, and the Portfolio page's Realised P&L section depends on them.
   - The design keeps parsing Trades rows when they are present. They are optional and not shown in the preview, so the existing behaviour does not regress.
   - Human: confirm this, or say that trades should be dropped.
2. **Screenshot function F.** The existing `capturePortfolio` (F) in `tools/screenshots/capture.mjs`, at lines 260–261 and 276–277, uses the `portfolio-upload-*` widget that this feature removes. `.claude/rules/e2e.md` forbids changing existing capture functions.
   - Human: allow the E2E agent to switch F to seed data through `/import`, or accept that F breaks.
3. **Test copies of main types.** `src/test/java` holds copies of main types that this feature deletes: `IbkrFlexQueryParser`, `OpenCsvIbkrFlexQueryParser` and `ImportIbkrSnapshotUseCase`. The test agent must remove or update them.

## What's done

- Request written (`docs/work-items/20/request.md`).
- Requirements written (`docs/work-items/20/requirements.md`).
- Requirements review complete (`docs/work-items/20/requirements-review.md`) — approved as-is.
- Design written (`docs/work-items/20/design.md`): plugin port, registry, session-held preview, two IBKR plugins, removal of `/portfolio/upload`, test approach.

## What's failing / blocked

- None

## Next

- Design review (spec agent, `doc-review.md` rules).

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
- 2026-12-06 — requirements_review PASS: 18 requirements map well to request, no scope creep, data-type selector and validation rules justified by design goals.
- 2026-12-06 14:37 — requirements_review PASS: Requirements approved as-is; 18 requirements map well to request, no scope creep, data-type selector and validation rules justified by design goals
- 2026-12-06 14:41 — design PASS: Design for 20-gui-import: ImportFormatPlugin port + registry (single Spring config), Flex Query and Activity Statement plugins, session-held preview, confirm via IbkrSnapshotRepository, /portfolio/upload removed; unit/MockMvc/E2E scenarios and H_gui_import screenshots; 3 open items in handoff.
- 2026-12-06 14:42 — design_review PASS: Design approved; fully implements all 18 requirements with comprehensive test coverage across unit, integration, and E2E layers
- 2026-12-06 14:45 — unit_test FAILED: unit_test stage failed: Tests written (T.FLEX1-12, T.ACT1-9, T.REG1-4, T.IMP1-5, T.IWEB1-8, PortfolioController T.WEB4 404/405, PortfolioApplicationServiceTest 3-arg ctor); mvn test fails with COMPILATION ERROR (missing production types: domain.model.importing.*, plugins, registry, use-case ports) - testing.md only allows interface stubs, so records/enums/classes cannot be stubbed without implementing.
- 2026-12-06 15:07 — unit_test FAILED: unit_test stage failed: Tests already written (T.FLEX1-12, T.ACT1-9, T.REG1-4, T.IMP1-5, T.IWEB1-8, PortfolioController T.WEB4); mvn test-compile still fails because Write to src/main/java is denied by permission settings, so compile skeletons (importing.* types, ports, registry, service, 2 plugins) could not be created.
- 2026-12-06 15:12 — unit_test PASS: Tests T.FLEX1-12, T.ACT1-9, T.REG1-4, T.IMP1-5, T.IWEB1-8 and PortfolioControllerTest postUpload_noLongerMapped fail as expected (not implemented / 404); compile skeletons added; no compile errors
- 2026-12-06 15:17 — dev PASS (attempt 1): Import plugins, registry, service, controller, import.html, nav link and Portfolio upload removal implemented; mvn test passes. Dead code left (delete was blocked by hook): ImportIbkrSnapshotUseCase, IbkrFlexQueryParser, OpenCsvIbkrFlexQueryParser.
- 2026-12-06 15:19 — reviewer round 1: FAIL — REQUEST_CHANGES: Delete obsolete classes (R16); consolidate ImportApplicationService bean instances in config
- 2026-12-06 15:24 — reviewer round 2: FAIL — REQUEST_CHANGES: Delete three obsolete classes from src/main/java (IbkrFlexQueryParser, OpenCsvIbkrFlexQueryParser, ImportIbkrSnapshotUseCase)
- 2026-12-06 15:28 — reviewer round 3: FAIL — REQUEST_CHANGES: Delete three obsolete classes from src/main/java (ImportIbkrSnapshotUseCase, IbkrFlexQueryParser, OpenCsvIbkrFlexQueryParser)
- 2026-12-06 15:28 — reviewer ESCALATED: reviewer requested changes 3 times — escalating to human. See docs/work-items/20/code-review.md
- 2026-12-06 15:49 — reviewer round 1: PASS — APPROVE — All design requirements met, all prior-round findings fixed.
- 2026-12-06 15:51 — e2e PASS: 31/31 passed (8 import.spec, 23 portfolio.spec); capture.mjs captureFeatureH added, not executed
- 2026-12-06 15:51 — pipeline done on feature/20-gui-import — ready for human merge
