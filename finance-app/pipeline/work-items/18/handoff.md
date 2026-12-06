# Handoff

**Issue:** #18  
**Feature:** Cross-branch status view for work items  
**Last updated:** 2026-12-06

## Status

- [x] Request
- [x] Requirements
- [ ] Requirements review
- [ ] Design
- [ ] Design review
- [ ] Implementation
- [ ] Verification
- [ ] Done

## Open items

- Human to review `docs/work-items/18/requirements.md`.

## What's done

- Branch `feature/18-status-view` from `claude-101`; B-19 linked to #18 (in-progress).

## Decisions

- Script at `bin/status.sh`; lists remote `feature/*` only.
- `orchestrate.sh` commits start files and pushes before the first stage; push failure warns only.
- Fetch by default; `--no-fetch` flag; fetch failure warns and continues.

## What's failing / blocked

- None

## Next

- Design (after requirements accepted).
