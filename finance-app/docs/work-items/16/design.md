# Design

**Issue:** #16

## Overview

This is a documentation-only change. No code under `src/` or `e2e/` changes.

**Part A, project maintenance.** Three new files form a traceable chain:

```
docs/ideas.md  ──(I-n accepted → G-xn)──▶  docs/goals.md  ──(G-xn)──▶  docs/backlog.md  ──(#issue)──▶  docs/work-items/<id>/
```

**Part B, current state:**

- `docs/projectplan.md` is split between `docs/features.md`, `docs/architecture.md` and `docs/backlog.md`.
- `docs/ai-workflow.md` is restored as the guide for the interactive workflow.
- `README.md` is rewritten as a short vision plus a two-part index.

**Single-source rules:**

- An idea is written only in `ideas.md`.
- A goal or milestone is defined only in `goals.md`.
- Status is held only in `backlog.md` (across items) and in `handoff.md` (stages within one item). `goals.md` carries no status. Milestone progress is read from the backlog rows that reference it.

## Components

### 1. `docs/ideas.md` (new)

```markdown
# Ideas

Inbox for high-level ideas. Append new ideas; never delete. Change only the State.
States: `new` · `accepted → G-xn` · `unconfirmed` · `rejected (reason)`.

| ID | Date | Idea | From | State |
|---|---|---|---|---|
| I-1 | 2026-08-30 | Original project idea (full text below) | — | split into I-2…I-10 |
| I-2 | 2026-08-30 | Unified view of cash across all bank accounts, per platform and total | I-1 | accepted → G-A1 |
| I-3 | 2026-08-30 | Investments (stocks, ESOPs) held on more than one platform in one view | I-1 | accepted → G-A2 |
| I-4 | 2026-08-30 | Pension fund and pillar 3a holdings | I-1 | accepted → G-A3 |
| I-5 | 2026-08-30 | Allocation per category, per platform and at portfolio level | I-1 | accepted → G-A4 |
| I-6 | 2026-08-30 | Custom labels on investments, viewed as user-defined categories | I-1 | accepted → G-A5 |
| I-7 | 2026-08-30 | Develop, deploy and test on Azure to learn basic Azure concepts | I-1 | accepted → G-B1, G-B2, G-B4 |
| I-8 | 2026-08-30 | Develop on the go: instruct Claude Code from an Android phone; Azure checks out, builds and deploys for testing | I-1 | accepted → G-B3 |
| I-9 | 2026-08-30 | Engineering approach: iterative small features; strong unit and E2E coverage; Java/Spring Boot/Thymeleaf | I-1 | accepted → Shared principles |
| I-10 | (projectplan.md date) | Phase 3 analytics: PnL over YTD/MTD/custom periods, FIFO cost basis, Sharpe ratio, volatility, max drawdown, benchmarks, allocation vs. target, charts | projectplan.md | unconfirmed (conflicts with the static-view emphasis) |

## I-1 Original project idea (2026-08-30)

> (verbatim text of project-initiation-goal.md)
```

- I-1 is kept verbatim as the source. I-2 to I-9 are the split the user asked for: one atomic idea per row, each mapped to a goal.
- I-10's date is the date of the `projectplan.md` commit that added Phase 3 (`git log -S "Sharpe" -- docs/projectplan.md`).
- Unrealised and realised PnL that #13 already delivers is not part of I-10's "unconfirmed" state. The note says so.

### 2. `docs/goals.md` (new)

```markdown
# Goals

Two goals of equal priority. Milestones are defined here; their status lives in `backlog.md`.

## Goal A: Finance app (consolidated portfolio view)
Outcome: one place to see cash and investments across all banks and platforms,
as a mostly static analysis view.
Non-goals: transaction processing, budgeting, cost control, trading.
From ideas: I-2 … I-6

| Milestone | Outcome | From |
|---|---|---|
| G-A1 Cash overview | Cash per account, per platform and in total, with as-of dates | I-2 |
| G-A2 Investment holdings | Holdings from several platforms (IBKR, UBS, …) in one view, in CHF | I-3 |
| G-A3 Pension and pillar 3a | Pension fund and pillar 3a holdings included | I-4 |
| G-A4 Allocation views | Allocation by category per platform and per portfolio | I-5 |
| G-A5 Custom labels | User-defined labels and views grouped by label | I-6 |

## Goal B: Azure learning (develop, deploy, test on Azure)
Outcome: the app runs and is tested on Azure, and each milestone teaches named Azure concepts.
Non-goals: production-grade scale or HA; multi-user hosting.
From ideas: I-7, I-8

| Milestone | Outcome | Learning outcome | From |
|---|---|---|---|
| G-B1 First deployment | The app runs on Azure, reachable and secured | (named when the service is chosen) | I-7 |
| G-B2 Test on Azure | E2E suite runs against the Azure deployment | | I-7 |
| G-B3 Mobile dev loop | A change instructed from the phone is built and deployed on Azure | | I-8 |
| G-B4 Operate | Config and secrets, logging and monitoring, backup and restore, cost checks | | I-7 |

## Shared principles (both goals)
From I-9: iterative small features; good unit and E2E coverage; Java 21 / Spring Boot / Thymeleaf;
dev setup now (VS Code + Claude Code, local Linux) and in future (phone + Azure).
```

Azure service choices stay open. The learning-outcome column is filled in when a milestone becomes a work item, and durable choices go to `docs/adr/`.

### 3. `docs/backlog.md` (rewritten)

```markdown
# Backlog

The only backlog. Each row traces to a goal milestone in `goals.md` or is `process`.
A row gets an issue number when it becomes a work item (`docs/work-items/<id>/`).
Priority: order of rows within Open. Stage-level status lives in the work item's `handoff.md`.
Types: feature · tech-debt · process. Status: open · in-progress · done · dropped.

## Open / in progress
| ID | Item | Goal | Type | Status | Issue |
## Done / dropped
| ID | Item | Goal | Type | Status | Issue |
```

Initial rows:

| ID | Item | Goal | Type | Status | Issue | Source |
|---|---|---|---|---|---|---|
| B-1 | Portfolio MVP | G-A2 | feature | in-progress | #13 | work item |
| B-2 | Documentation restructure | process | process | in-progress | #16 | work item |
| B-3 | Total row visual styling (bold, colour, icon) | G-A1 | feature | open | | projectplan deferred C |
| B-4 | `data-testid` on the total label cell | G-A1 | tech-debt | open | | projectplan deferred C |
| B-5 | Wire `AuthenticationApplicationService` into Spring Security, or remove it | process | tech-debt | open | | projectplan tech debt |
| B-6 | Automate Playwright/Chromium install in the dev container | process | tech-debt | open | | projectplan tech debt |
| B-7 | Extract ADRs from archived work items | process | process | open | | old backlog.md |
| B-8 | Pension fund and pillar 3a holdings | G-A3 | feature | open | | goals |
| B-9 | Allocation views | G-A4 | feature | open | | goals |
| B-10 | Custom labels | G-A5 | feature | open | | goals |
| B-11 | First Azure deployment + `docs/deployment.md` | G-B1 | feature | open | | goals; request out-of-scope |
| B-12 | Run E2E against the Azure deployment | G-B2 | feature | open | | goals |
| B-13 | Mobile dev loop via Azure | G-B3 | process | open | | goals |
| B-14 | Operations runbook `docs/operations.md` | G-B4 | process | open | | goals; request out-of-scope |
| B-15 | Agentic redesign for documentation organization | process | process | (from #8 handoff) | #8 | work item |
| B-16 | Orchestrator per-stage branch guard | process | process | done | #15 | out-of-repo TODO |
| B-17 | Orchestrator stage START/END logging | process | process | done | #15 | out-of-repo TODO |
| B-18 | Move `handoff.md` (pipeline status) out of `docs/work-items/<id>/` into a per-item folder under `pipeline/`; `docs/work-items/` keeps only design documents | process | process | open (parked) | | user, during #16 design |

- The Source column is for this migration only and is not kept in `backlog.md`.
- B-16 and B-17 are already done (commit `235a3be`). They are recorded as `done` so the TODO notes kept outside the repo can be retired.
- B-15: #8's handoff shows Tests, E2E and Done unchecked. Set the status to `in-progress` unless the human confirms it is done. This is open question 1.
- The order of the open rows is a first proposal. The human sets the priority.

### 4. `docs/features.md` (new)

```markdown
# Features (shipped)

| # | Feature | Notes | Goal | Work item |
```

- It holds rows 1.0 to 2.7, copied from the `projectplan.md` Implemented Features table. Their Goal is `G-A1`; 1.0 and 1.1 are `—` (foundation). Their Work item is `—`, because they predate work items.
- **Rule:** a row is added when a backlog feature reaches `done`.

### 5. `docs/architecture.md` (edited)

- Append `## Domain Model` (Entities, Enumerations) and `## CSV Import Format`, copied verbatim from `projectplan.md`.
- Check the entities against `src/main/java/.../domain/model` before copying. If #13 has added entities, list them too. The check is read-only, and the source stays untouched.

### 6. `docs/ai-workflow.md` (restored)

```markdown
# Interactive Workflow
## When to use which workflow
  Interactive: exploratory or small items, design discussion, anything needing human judgement per step.
  Automated (`docs/agentic-workflow.md`): a feature with a settled request, run end-to-end by orchestrate.sh.
  Both use the same documents (`docs/work-items.md`).
## Feature delivery sequence
  0. Pick a backlog row → create issue → set Issue + status in-progress → create docs/work-items/<id>/
  1. request.md
  2. requirements.md → requirements-review.md
  3. design.md → design-review.md (+ ADR extraction)
  4. Unit tests first (src/test/java)
  5. Implementation (src/main/java) until tests pass
  6. Code review → code-review.md
  7. E2E (e2e/) + screenshot capture
  8. Done: handoff.md all checked; backlog row → done; features.md row added; human merges
  handoff.md is updated after every step.
## Role rules (links, not copies)
  .claude/rules/{spec,doc-review,testing,dev,reviewer,e2e,interaction,thymeleaf-templates}.md; CLAUDE.md
```

- The stage names match `docs/agentic-workflow.md` and `docs/work-items.md`.
- The context-files table is dropped. `docs/work-items.md` and `CLAUDE.md` already cover it.
- The dangling "remains below" note is removed.

### 7. `README.md` (rewritten)

- **Vision:** two goals in one line each, linking to `docs/goals.md`. Remove "no cloud dependency" and "local-first, zero-infrastructure" from the intro.
- **Design principles:** keep single owner, privacy by default and domain-driven. Reword "Local-first" as "Local-first today: CSV files in `~/.finance-app/data/`; Azure storage choice open (G-B1)".
- **Index, Project maintenance:** `docs/ideas.md`, `docs/goals.md`, `docs/backlog.md`.
- **Index, Current state:** `docs/architecture.md`, `docs/adr/`, `docs/features.md`, `docs/ai-workflow.md`, `docs/agentic-workflow.md`, `docs/work-items.md`, `docs/work-items/`.
- **Index, History:** `archive/`, `ai/prompts/`, `ai/completed-plans/`.

### 8. Reference fixes and deletions

| File | Change |
|---|---|
| `README.md` | Covered by component 7 |
| `docs/work-items.md` | Folder tree: show the path as `archive/.claude/context/`. Migration note: past tense ("were moved to `archive/.claude/context/`"). Add one line under the folder layout: "Work items start from a row in `docs/backlog.md`." |
| `docs/agentic-workflow.md` line 80 | `.claude/context/` → "the former `.claude/context/` (now `archive/.claude/context/`)" |
| `CLAUDE.md`, `.claude/agents/project-guide.md` | No change; they reference `ai-workflow.md`, which stays |
| `../CLAUDE.md` (workspace) | No change; no matches |
| Delete | `docs/projectplan.md`, `project-initiation-goal.md` (`git rm`) |

The finance-app `CLAUDE.md` "Document Structure" section gains one line, `Project maintenance: docs/ideas.md → docs/goals.md → docs/backlog.md`, so agents can find the backlog.

## Data flow / behaviour

| Source | Destination |
|---|---|
| `project-initiation-goal.md` | `ideas.md` I-1 (verbatim); split into I-2 to I-9 |
| `README.md` Vision | Replaced by `goals.md`; README keeps a short summary |
| `projectplan.md` Implemented Features | `features.md` |
| `projectplan.md` Phase 2 deferred | `backlog.md` B-3, B-4 |
| `projectplan.md` Phase 3 | `ideas.md` I-10 (unconfirmed) |
| `projectplan.md` Domain Model, CSV Import Format | `architecture.md` |
| `projectplan.md` Known Technical Debt | `backlog.md` B-5, B-6 |
| Old `backlog.md` | `backlog.md` B-7 |
| Out-of-repo TODOs | `backlog.md` B-16, B-17 |
| `ai-workflow.md` (`be603d7`) delivery sequence | `ai-workflow.md`, adapted |

**Commits** (each `Refs #16`, on `feature/16-doc-restructure`):

1. `ideas.md` + `goals.md`; `git rm project-initiation-goal.md`
2. `backlog.md`
3. `features.md` + `architecture.md`; `git rm docs/projectplan.md`
4. `ai-workflow.md`
5. `README.md`, `CLAUDE.md` and reference fixes in `work-items.md` and `agentic-workflow.md`
6. **Parked-requirement check (no commit by default):** with the human, review B-18. Decide whether it becomes its own work item and what else moves with `handoff.md` (`cost.md`, `result.json`, `workflow-state.json`, review records). It is not implemented in #16.

## Test approach

There is no unit, MockMvc or E2E testing, because no code changes. Verify with these checks, run from `finance-app/`:

```bash
# 1. No stale references outside history
grep -rnE "projectplan\.md|project-initiation-goal|\.claude/context" \
  --exclude-dir={archive,ai,target,node_modules,.git,work-items} --exclude-dir=resources . \
  | grep -v "archive/\.claude/context"          # expect: no output

# 2. README index links resolve
grep -oE "\]\(([^)#]+)\)" README.md | sed -E 's/\]\((.*)\)/\1/' | while read -r p; do [ -e "$p" ] || echo "MISSING $p"; done

# 3. Traceability: every backlog Goal exists in goals.md (or is "process")
for g in $(grep -oE "G-[AB][0-9]+" docs/backlog.md | sort -u); do grep -q "$g" docs/goals.md || echo "UNKNOWN $g"; done

# 4. Every accepted idea points at an existing goal
for g in $(grep -oE "accepted → [^|]*" docs/ideas.md | grep -oE "G-[AB][0-9]+" | sort -u); do grep -q "$g" docs/goals.md || echo "UNKNOWN $g"; done

# 5. Deleted files are gone
ls docs/projectplan.md project-initiation-goal.md 2>&1 | grep -c "No such"   # expect: 2
```

Manual checks:

- `features.md` has rows 1.0 to 2.7.
- `architecture.md` has the Domain Model and CSV Import Format sections.
- In `ai-workflow.md`, the stage names match `agentic-workflow.md` line 1.

## Risks / open questions

1. **#8 status.** Its handoff leaves Tests, E2E and Done unchecked. Should B-15 be `done` or `in-progress`? The human decides; the default is `in-progress`.
2. **Backlog priority.** The order of the open rows is a proposal. The human reorders it.
3. **Local-first vs Azure.** CSV storage on the local disk conflicts with an Azure deployment. This is recorded as an open choice under G-B1 and is not decided here.
4. **Drift risk.** `features.md` and `backlog.md` both change when a feature ships. Step 8 of `ai-workflow.md` and the orchestrator's final stage are the only places that update them. The orchestrator does not do this today, and changing it is out of scope; it is a follow-up backlog row, added at the end of implementation.
5. **ADR candidates** for design review: "`backlog.md` is the single backlog; GitHub issues are created only for work items" and "ideas → goals → backlog chain with ID traceability".
6. **Parked: B-18.** The user wants `handoff.md` moved out of the work-item design folder into `pipeline/<id>/`. It is parked and reviewed at commit step 6. Until then, #16 keeps writing status to `docs/work-items/<id>/handoff.md` as the current rules require.

## Related ADRs

- None yet. See risk 5 for candidates to extract in design review.

## Agentic instructions

Guidelines for how agents should use the documents in this work item.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Read for original intent. Do not modify. |
| `requirements.md` | Single source of truth for what to build. |
| `requirements-review.md` | Historical record only. Do not read unless linked from handoff. |
| `design.md` | Single source of truth for how to build. |
| `design-review.md` | Historical record only. Do not read unless linked from handoff. |
| `handoff.md` | Status and open items. Update after each stage. |
| `cost.md` | Record approximate token usage for the stage. |
| `docs/adr/` | Read related ADRs before deciding. |

### Stage rules

- Agents must not edit live documents after they are approved, unless the human explicitly reopens them.
- Agent artifacts (`handoff.md`, `cost.md`, `result.json`, etc.) may be written freely.
- If an agent needs a clarification that changes requirements or design, stop and record the question in `handoff.md`.
- Do not duplicate content between a live document and its review record.

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not push or merge branches.
