# Request

**Issue:** #16
**Title:** Project documentation restructure: maintenance (ideas → goals → backlog) and current-state docs

## Original idea

Split the project documentation into two parts:

1. **Project maintenance.** High-level ideas live in one place. Those ideas are split into project goals. Every backlog item is documented in one place.
2. **Current project documentation and workflow tracking.** This covers what the system is, what is built, how work flows, and where each item stands.

Input: `Document improvement proposal.md` in this folder. That proposal covers part 2 well. It does not give an explicit ideas → goals → backlog chain or a single backlog.

## Why

- **Ideas are in two places and disagree.** The raw ideas are only in `project-initiation-goal.md`, which is in the project root and not indexed. The `README.md` vision contradicts it: it says "no cloud dependency", leaves out the Azure goal, and stresses PnL, Sharpe ratio and benchmarks over a static, consolidated view.
- **No goals document exists.** Goal A (finance app) and Goal B (Azure learning) are only prose. They are equally important.
- **The backlog is spread over four places:** `docs/projectplan.md` (next up, deferred items, Phase 3, tech debt), `docs/backlog.md`, GitHub issues, and agent memory (for example, the orchestrator branch-check TODO).
- **Some current-state documents are stale or broken.** `README.md` links to `.claude/context/`, which no longer exists. `docs/ai-workflow.md` is a stub. `projectplan.md` points to archived or missing sources.
- **There is no cross-item status view**, and no home yet for Azure deployment or operations.

## Rough scope

### Part A: Project maintenance

- **`docs/ideas.md`:** an idea inbox in one place. Move `project-initiation-goal.md` in unedited as the first entry. Record the Phase 3 analytics ideas (PnL periods, Sharpe ratio, volatility, benchmarks, charts) here as *unconfirmed*, because they conflict with the "static view" emphasis. Delete the root file.
- **`docs/goals.md`:** Goal A (product: consolidated cash and investments, per platform, investment types incl. ESOPs, pension and pillar 3a, custom labels, static analysis) and Goal B (Azure learning: develop, deploy and test on Azure). Each goal states:
  - outcomes,
  - non-goals,
  - milestones,
  - the ideas it comes from.
- **`docs/backlog.md`:** the only backlog. Each row records:
  - the item,
  - its goal (A, B or process),
  - its type (feature, tech-debt or process),
  - its status,
  - its issue/work-item number.

  Bring in the items from `projectplan.md` (deferred, tech debt), the current `backlog.md`, and open TODOs held outside the repo. An item gets a GitHub issue only when it becomes a work item. The status column is also the cross-item tracking view.

### Part B: Current documentation and workflow

- **`README.md`:** a short vision taken from `goals.md`, plus an index of current documents only.
- **`docs/architecture.md`:** add the domain model and CSV import format from `projectplan.md`.
- **`docs/features.md`:** what has shipped (the "Implemented Features" table from `projectplan.md`).
- **`docs/work-items.md`:** absorb what is still useful from `docs/ai-workflow.md` (the interactive workflow), then delete `ai-workflow.md`.
- **Retire `docs/projectplan.md`** once its content has moved.
- **Fix references** to retired files (README, `CLAUDE.md`, agent rules, templates).

### Order

1. ideas
2. goals
3. backlog
4. Part B moves and the index
5. reference fixes

## Out of scope

- `docs/deployment.md` and `docs/operations.md`: create them only when the Azure work starts. They are tracked as Goal B backlog items.
- Changes to the pipeline (`orchestrate.sh`, agent settings).
- Changes to the content of existing work items or ADRs.

## Acceptance criteria

- Each of ideas, goals and backlog has exactly one file. Each goal traces back to ideas, and each backlog item traces back to a goal.
- Both goals are stated as equally important. Goal A reflects the static, consolidated-view emphasis.
- No backlog or TODO items remain outside `docs/backlog.md`. Issue numbers are references, not a second list.
- `README.md` links only to existing, current documents and does not contradict `goals.md`.
- No live document references `projectplan.md`, `project-initiation-goal.md`, `ai-workflow.md` or `.claude/context/`. The archive is exempt.

## Notes

- Work item #13 (Portfolio MVP) already includes unrealised and realised PnL. Its backlog entry stays as is. Only the broader Phase 3 analytics become unconfirmed ideas.
- `gh` is not authenticated in the dev container, which is one more reason to keep `backlog.md` as the master list.
