# Documentation Map & Agent Conventions

This project separates **macro project state** (`docs/project/`) from **isolated task execution** (`docs/work-items/`). All AI agents must follow this guide.

## 1. Session Lifecycle (interactive sessions)

Mandatory for interactive sessions. **Headless pipeline stage agents are exempt:** they follow only their stage prompt and rules file; `orchestrate.sh` keeps status in `handoff.md`.

- **On Session Start:**
  1. Read `docs/project/handover.md` to understand current state and immediate next steps.
  2. Read `docs/retro.md` to avoid known pitfalls.
  3. Locate the active folder in `docs/work-items/` (referenced in `handover.md`).
- **Before Writing Code:**
  1. Ensure `request.md`, `plan.md`, and `test-plan.md` exist in the active work-item folder (`fix` workflow: `request.md` only).
  2. Pause for review (or run a critic pass into `reviews/`) before implementation.
- **On Session End / Task Completion:**
  1. Append a concise summary to `docs/journal/YYYY-MM.md`.
  2. Add any new generalizable lessons to `docs/retro.md`.
  3. Rewrite `docs/project/handover.md` (from `docs/project/template/handover.md`) with the updated state for the next session.

## 2. Directory Index & Update Rules

| Path | Purpose | Agent Read/Write Rules |
| :--- | :--- | :--- |
| `docs/architecture.md` | System design & data flow. | **Read** for context. **Update** only when a work item changes system structure. |
| `docs/ai-workflow.md` | Interactive delivery sequence. | **Read** when delivering a feature interactively. |
| `docs/agentic-workflow.md` | Automated pipeline: roles, enforcement, contracts. | **Read** before running or changing the pipeline. |
| `docs/retro.md` | Curated rules, anti-patterns, and lessons learned. | **Always read** at start. **Append** concise bullets; do not write narratives. |
| `docs/journal/YYYY-MM.md` | Chronological session log. | **Append-only** at end of session. Never load old months unless asked. |
| `docs/adrs/NNN-title.md` | Architecture Decision Records ([rules](adrs/README.md)). | **Read** relevant files. **Create** a new numbered file for significant decisions. |
| `docs/project/handover.md` | Active context bridge between sessions. | **Always read** first. **Overwrite** at session end with current status & next step. |
| `docs/project/ideas.md` | Idea inbox: every high-level idea with its state. | **Append** new ideas here first. |
| `docs/project/roadmap.md` | Goals and milestones. | **Read** for scope alignment. **Update** when milestones shift. |
| `docs/project/backlog.md` | The only backlog; every row has a goal and status. | **Update** via `tools/ai/backlog.py`. |
| `docs/project/changelog.md` | Product features in progress and shipped. | **Update** when a work item completes; the pipeline does it via `tools/ai/features_status.py`. |
| `docs/work-items/_template/` | Standard boilerplate for new tasks. | **Copy** to `docs/work-items/NNN-short-name/` when starting new work. |
| `pipeline/work-items/_template/` | `handoff.md` and `cost.md` boilerplate. | **Copy** to `pipeline/work-items/NNN-short-name/`. |
| `archive/` | Superseded documents, kept unchanged. | **Ignore** by default. |

`handover.md` and `handoff.md` differ: `docs/project/handover.md` bridges **sessions**; `pipeline/work-items/<id>/handoff.md` holds the status and open items of **one work item**.

## 3. Work Items

Every work item starts as a backlog row and a GitHub issue. It has two folders with the same `<id>`, and the branch `feature/<id>`:

| `docs/work-items/<id>/` | Role | Purpose |
| :--- | :--- | :--- |
| `request.md` | Live | What to build: objective, context, requirements, acceptance criteria, scope. Ends with the raw request under `## Original request`. |
| `plan.md` | Live | How to build it, with links to ADRs. |
| `test-plan.md` | Live | How to verify it. |
| `reviews/request-review.md`, `reviews/plan-review.md`, `reviews/test-plan-review.md` | Record | Findings and resolutions for the document of the same name. |
| `reviews/code-review.md` | Record | Code review rounds. |

| `pipeline/work-items/<id>/` | Purpose | Committed |
| :--- | :--- | :--- |
| `handoff.md` | Status and open items; nowhere else | Yes |
| `cost.md` | Token / cost notes | Yes |
| `missing-types.md` | Production types the new tests need (ADR-006); removed once they exist | While it exists |
| `result.json`, `workflow-state.json`, `logs/` | Run state and logs | No (gitignored) |

- **Review isolation:** findings and resolution logs go only in `reviews/`. After a review is accepted, update the live document; do not copy its text into the review.
- **`## Original request`** is always the last section of `request.md` and marks the spec as complete: `orchestrate.sh` writes it, and resumes after the spec stage when it is present. Do not add it to a request that still needs the spec stage, and never edit it afterwards.
- **Decisions** that outlive the work item are extracted into `docs/adrs/` during plan review and linked from `plan.md` under "Related ADRs".
- **Live documents are frozen** once approved, unless a human reopens them.

## 4. Naming & Formatting Conventions

- **Work Items:** `NNN-short-name`: the GitHub issue number padded to 3 digits, plus kebab-case, at most 30 characters (`020-gui-import`). Issue references stay `#20`.
- **ADRs:** 3-digit zero-padded prefixes (`001-shared-table-style.md`), numbered sequentially, never reused.
- **Journal:** Group by `YYYY-MM.md` to prevent single-file context bloat.
- **Keep Files Concise:** Prefer bullet points and tables over long prose to preserve context window tokens.

## 5. Documents from before this scheme

Converted on 2026-12-25. Work items 008–032 and ADRs 001–007 were renamed and split; their text is otherwise unchanged, so prose there still uses the old names. Reviews keep their original format.

| Old | New |
| :--- | :--- |
| `docs/work-items/<issue#>[-slug]/`, `pipeline/work-items/<issue#>[-slug]/` | `NNN-short-name/` |
| `requirements.md`; raw `request.md` | `request.md`; its `## Original request` section |
| `design.md`; its "Test approach" section | `plan.md`; `test-plan.md` |
| `requirements-review.md`, `design-review.md`, `code-review.md` | `reviews/request-review.md`, `reviews/plan-review.md`, `reviews/code-review.md` |
| `docs/adr/NNNN-*.md`, `ADR-NNNN` | `docs/adrs/NNN-*.md`, `ADR-NNN` |
| `docs/goals.md`, `docs/features.md` | `docs/project/roadmap.md`, `docs/project/changelog.md` |
| `docs/backlog.md`, `docs/ideas.md` | `docs/project/` |
| `docs/work-items.md`, `docs/work-items/README.md` | this file |
| `templates/` | `docs/work-items/_template/`, `pipeline/work-items/_template/` |

Files of the older `.claude/context/` folder (PLAN_*, REQUEST_*, REVIEW_*, COST_*, HANDOFF) are unchanged in `archive/.claude/context/`.
