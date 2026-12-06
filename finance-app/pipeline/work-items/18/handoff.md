# Handoff

**Issue:** #18  
**Feature:** Cross-branch status view for work items  
**Last updated:** 2026-12-06

## Status

- [x] Request
- [x] Requirements
- [ ] Requirements review
- [x] Design
- [x] Design review
- [x] Implementation
- [x] Verification (design "Test approach" 1–11)
- [ ] Done

## Open items

- None

## What's done

- `bin/status.sh` (commit plan 1): test checks 1–7 and 1b pass in a scratch clone with a bare origin.
- `orchestrate.sh` `start_publish` + header + final log line (commit plan 2): tests 8–11 pass (start commit = request + handoff only, branch on origin before the agent ran; unreachable origin → warning, stage still committed; walls 61/61; `bash -n`).
- Docs (commit plan 3): `docs/ai-workflow.md` step 0 + status line, `docs/agentic-workflow.md` push-at-start bullet, `CLAUDE.md` Git bullet, `project-guide.md` description + status note.
- Branch `feature/18-status-view` from `claude-101`; B-19 linked to #18 (in-progress).

## Decisions

- Script at `bin/status.sh`; lists remote `feature/*` only.
- `orchestrate.sh` commits start files and pushes before the first stage; push failure warns only.
- Fetch by default; `--no-fetch` flag; fetch failure warns and continues.

- Status view lists only handoffs changed on the branch vs `origin/claude-101` (`STATUS_BASE`); decided during implementation.

## What's failing / blocked

- None

## Next

- Human: confirm, then merge into claude-101; backlog B-19 → done.
