# Handoff

**Issue:** #22  
**Feature:** 22-account-import  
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

- Req 20: preselecting Accounts on the Import page depends on whether the page already supports a query parameter. Design to check and decide.
- Req 10: atomicity of mapping-file write vs snapshot write is left to design (neither may persist alone on failure).
- Req 12: design must choose how `JsonFileAccountIdResolver` sees mapping changes without restart.
- Req 20: design to confirm the old Accounts upload endpoint has no other users before removing it.

## What's done

- Requirements written in `docs/work-items/22/requirements.md` (22 requirements, acceptance criteria).

## Next

- Requirements review, then design.

## Pipeline log

(Appended by orchestrate.sh.)

- 2026-12-06 20:37 — work item started on feature/22-account-import
- 2026-12-06 20:39 — spec PASS: Requirements for 22-account-import written (22 reqs, acceptance criteria); handoff lists 4 open design items.
- 2026-12-06 20:40 — requirements_review PASS: Requirements approved as-is; well-scoped, clear, and ready for design. No complexity creep identified.
