# Handoff

**Issue:** #16
**Feature:** Documentation restructure (ideas → goals → backlog; current-state docs)
**Last updated:** 2026-12-06

## Status

- [x] Request
- [x] Requirements
- [ ] Requirements review (skipped: interactive session, human reviewed each document)
- [x] Design
- [ ] Design review (skipped, same reason; ADR candidates in design.md risk 5 not yet extracted)
- [x] Implementation (design commits 1–5)
- [x] Tests (verification checks in design.md: all pass, see below)
- [ ] E2E (n/a: documentation only)
- [x] Done (merged into claude-101, 2026-12-06; open items below carried as follow-ups for the human)

## Open items

- **B-15 (#8) status:** the default is `in-progress`. The human confirms or sets it to `done`.
- **Backlog priority:** the order of the open rows is a proposal. The human reorders it.
- **ADR candidates (design.md risk 5):** extract to `docs/adr/` or drop.

## What's done

- `docs/ideas.md`, `docs/goals.md`, `docs/backlog.md`, `docs/features.md` created.
- `docs/ai-workflow.md` restored.
- `README.md` rewritten.
- `docs/architecture.md` gained the domain model and CSV format.
- `project-initiation-goal.md` and `docs/projectplan.md` deleted.
- Reference fixes in `docs/work-items.md`, `docs/agentic-workflow.md` and `CLAUDE.md`.
- The domain model and CSV format were updated against the current source. The `projectplan.md` copy was stale: it lacked `asOfDate`, the IBKR/Portfolio classes and `Role`.

- Parked requirement B-18 reviewed with the human (design step 6): it became work item #17.

## Accepted exceptions to the stale-reference grep

- `docs/ideas.md` I-10 "From: former `docs/projectplan.md`": provenance, not a link.
- `docs/agentic-workflow.md` §2 (line 48): incident history explaining why `.claude/` is write-protected. Rewriting it would lose the explanation.

## Noticed, out of scope

- `docs/agentic-workflow.md` §4 Sequence diagram still shows Spec → Test → Dev → Review → E2E, without the review stages its title lists. Candidate backlog row.
