# Handoff

**Issue:** #22  
**Feature:** 22-account-import  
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

- E2E/screenshots: existing `tools/screenshots/capture.mjs` functions `csv_import` and `csv_validation` drive the Accounts upload form removed by req 20. `.claude/rules/e2e.md` forbids editing existing capture functions — human to decide: allow the E2E agent to update/remove them, or accept they break.
- Later cleanup (out of scope for #22): `ImportAccountsUseCase`, `ImportResult`, `AccountFileParser`, `OpenCsvAccountParser` and the `importAccountsUseCase` bean become unused once `POST /accounts/import` is removed.
- Design review: candidate ADR "in-app anonymisation on confirm (mapping before snapshot, compensation; resolver reloads on change)".

Resolved in design (`docs/work-items/22/design.md`): Import page has no preselect mechanism → not changed (req 20); mapping-then-snapshot with compensation (req 10); resolver reloads on `lastModified`/`size` change (req 12); `POST /accounts/import` has no other `src/main` caller → removed (req 20).

## What's done

- Requirements written in `docs/work-items/22/requirements.md` (22 requirements, acceptance criteria).
- Design written in `docs/work-items/22/design.md` (components, data flow, unit/MockMvc/integration/E2E test scenarios, screenshots `J_account_import`).

## Next

- Design review.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-06 20:37 — work item started on feature/22-account-import
- 2026-12-06 20:39 — spec PASS: Requirements for 22-account-import written (22 reqs, acceptance criteria); handoff lists 4 open design items.
- 2026-12-06 20:40 — requirements_review PASS: Requirements approved as-is; well-scoped, clear, and ready for design. No complexity creep identified.
- 2026-12-06 20:46 — design PASS: Design for 22-account-import: ACCOUNTS data type, 2 plugins + AccountsImportTarget (mapping-then-snapshot with compensation), reloading id resolver, Accounts upload removed; test approach incl. E2E migration and J_account_import screenshots.
- 2026-12-06 20:48 — design_review PASS: Design approved as-is; ADR-0003 extracted for anonymisation approach. All requirements addressed, test approach comprehensive, significant decision on mapping/snapshot ordering documented.
- 2026-12-06 20:54 — unit_test PASS: Wrote tests T.AN1-5, T.BAS1-13, T.FAC1-8, T.AIT1-9, T.JMR1-4, T.JAR1-2, T.IASA1, T.IWA1-4, T.ACL1-3 (9 classes); compile skeletons added; all fail at runtime (UnsupportedOperationException / no ACCOUNTS enum / missing template elements), none at compile time. Old AccountControllerTest upload-endpoint tests and AccountIdResolver test files untouched; Dev must account for them.
- 2026-12-06 21:18 — dev PASS (attempt 1): Implemented ACCOUNTS import (plugins, target, anonymiser, mapping repo, reloading resolver, UI changes); mvn test passes.
- 2026-12-06 21:21 — reviewer round 1: PASS — APPROVE — All requirements and design decisions correctly implemented; no correctness issues found.
- 2026-12-06 21:25 — e2e FAIL: 0/14 verified: port 8080 held by a pre-existing backend using local/anonym_to_real_id.json, so MAPPING_FILE override could not apply; run aborted
