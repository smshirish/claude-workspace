# Requirements

**Issue:** #16
**Title:** Project documentation restructure: maintenance (ideas → goals → backlog) and current-state docs

## Summary

Restructure the project documentation into two parts:

- **Part A, project maintenance:** one file each for ideas, goals and the backlog, linked as a chain (idea → goal → backlog item).
- **Part B, current state:** documents that describe the system as built and the workflow. They include a README index that lists only current documents.

Restore `docs/ai-workflow.md` as the guide for the interactive workflow, next to `docs/agentic-workflow.md`, which covers the automated pipeline. Retire the documents whose content moves. Fix every live reference to them.

## Questions asked

- What is the single backlog, `backlog.md` or GitHub issues? → `docs/backlog.md`. A GitHub issue is created only when an item becomes a work item. The issue number is then a reference in the backlog row.
- What happens to Phase 3 analytics (PnL periods, Sharpe ratio, volatility, benchmarks, charts)? → They go to `ideas.md` as *unconfirmed*. They conflict with the static-view emphasis.
- Where does the charter go? → It is split. The raw ideas go to `ideas.md` and the stated goals go to `goals.md`. `project-initiation-goal.md` is removed.
- What happens to `ai-workflow.md`? → It is kept and restored as the interactive-workflow guide. Commit `68c4d40` (#11) cut it from 108 to 24 lines. Most of the removed content now lives in `.claude/rules/` and `CLAUDE.md`, but the interactive Feature Delivery Sequence was lost, not moved.
- Are deployment and operations docs in scope? → No. They are Goal B backlog items, created when the Azure work starts.
- Is the cross-item status tracker a separate document? → No. The status column in `backlog.md` serves that purpose.

## Requirements

### Part A: Project maintenance

1. **`docs/ideas.md`** is the only place for high-level ideas.
   - The first entry is the original text of `project-initiation-goal.md`, moved verbatim with its date.
   - Each idea has a short ID (`I-1`, `I-2`, …), a date and a state: `new`, `accepted → G-x`, `unconfirmed` or `rejected`.
   - The Phase 3 analytics from `projectplan.md` are recorded as one or more `unconfirmed` ideas.
   - New ideas are appended. Ideas are not deleted, only given a new state.

2. **`docs/goals.md`** is the only place for project goals.
   - It holds two top-level goals of equal priority:
     - **Goal A, finance app:** a consolidated, mostly static view of cash and investments. It covers multiple bank accounts and platforms, investment types (stocks, ESOPs, pension fund, pillar 3a), per-platform and portfolio-level allocation, and custom labels. It is not for transaction processing or cost control.
     - **Goal B, Azure learning:** develop, deploy and test the app on Azure, learning basic Azure concepts along the way.
   - Each goal states its outcomes, its non-goals, its milestones (`G-A1`, `G-B1`, …) and the idea IDs it comes from.
   - Engineering principles that apply to both goals are listed once in a shared section: iterative delivery, strong unit and E2E coverage, the tech stack, and the dev setup now and in future.

3. **`docs/backlog.md`** is the only place for backlog items.
   - It is a table with these columns: ID (`B-n`), item, goal or milestone (`G-A…`, `G-B…` or `process`), type (`feature`, `tech-debt` or `process`), status (`open`, `in-progress`, `done` or `dropped`), and issue/work item (`#n` or empty).
   - It takes in, without loss:
     - the existing `backlog.md` entry,
     - the deferred Feature C items and the Known Technical Debt from `projectplan.md`,
     - open work items #13 and #16,
     - the open TODOs currently held outside the repo (orchestrator per-stage branch check; stage start/end logging).
   - Deployment and operations documentation for Azure is listed as Goal B items.
   - The status column is the cross-item view of where each work item stands. Per-stage detail stays in each item's `handoff.md`.

### Part B: Current documentation and workflow

4. **`README.md`** contains:
   - a short vision consistent with `goals.md`, naming both goals, with no "no cloud dependency" claim,
   - design principles that still hold,
   - a documentation index split into "Project maintenance" (ideas, goals, backlog) and "Current state" (architecture, ADRs, features, workflow, work items), listing only existing files.

5. **`docs/architecture.md`** gains the Domain Model (entities, enumerations) and CSV Import Format sections from `projectplan.md`.

6. **`docs/features.md`** holds the Implemented Features table from `projectplan.md`. It is the record of what has shipped and links the work item where one exists.

7. **`docs/ai-workflow.md`** is restored as the human-readable guide for the interactive workflow.
   - It restores the Feature Delivery Sequence from `be603d7:finance-app/docs/ai-workflow.md`, adapted to the current structure:
     - work-item documents (`request.md` → `requirements.md` → `design.md`) replace `PLAN.md`,
     - `handoff.md` replaces `HANDOFF.md`,
     - tests come before implementation, per `.claude/rules/interaction.md`,
     - code review and E2E steps are included.
   - For agent constraints, interaction style, UI conventions and token rules, it links to the files in `.claude/rules/` and `CLAUDE.md` instead of copying them.
   - It states when to use the interactive workflow and when to use the automated pipeline. Its stage names must not contradict `docs/agentic-workflow.md` or `docs/work-items.md`.
   - The context-files table is kept only if it adds something beyond `docs/work-items.md`; otherwise it is removed. The dangling "remains below" note is removed.

8. The following are deleted after their content has moved:
   - `docs/projectplan.md`
   - `project-initiation-goal.md`

9. **References are updated** in every live document that points to a deleted file or to `.claude/context/`:
   - `README.md`
   - `CLAUDE.md` (finance-app)
   - `../CLAUDE.md` (workspace)
   - `.claude/agents/project-guide.md`
   - `docs/agentic-workflow.md`
   - `docs/work-items.md`

   Historical material is left unchanged: `archive/`, `ai/prompts/`, `ai/completed-plans/`, `src/main/resources/ai/` and existing work-item folders.

## Acceptance criteria

- [ ] `docs/ideas.md`, `docs/goals.md` and `docs/backlog.md` exist. No other live document holds ideas, goals or backlog items.
- [ ] Every goal milestone lists the idea IDs it comes from. Every backlog row names a goal milestone or `process`.
- [ ] Goals A and B are stated as equally important. Goal A reflects the static, consolidated-view emphasis.
- [ ] Every item from the old `backlog.md`, the deferred items and the Known Technical Debt in `projectplan.md`, and the out-of-repo TODOs appears in `docs/backlog.md`.
- [ ] `docs/features.md` lists features 1.0–2.7. `docs/architecture.md` contains the Domain Model and CSV Import Format.
- [ ] `docs/projectplan.md` and `project-initiation-goal.md` no longer exist.
- [ ] `docs/ai-workflow.md` contains a Feature Delivery Sequence that matches the current work-item documents. It links to `.claude/rules/` rather than copying them, and has no dangling notes.
- [ ] Running `grep -rE "projectplan\.md|project-initiation-goal|\.claude/context"`, excluding the historical paths in requirement 9, returns no matches.
- [ ] Every link in the `README.md` index resolves to an existing file.

## Out of scope

- Creating `docs/deployment.md` or `docs/operations.md` (they are Goal B backlog items).
- Changes to the pipeline code (`orchestrate.sh`, `.claude/orchestration/settings/`).
- Changes to the content of existing work items, ADRs or templates.
- Creating or closing GitHub issues.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`. Do not read `requirements-review.md` unless handoff links to it.
