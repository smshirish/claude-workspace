# Finance App

A single-owner personal finance web application that gives a consolidated, mostly static view of cash and investments across banks and platforms. It is also the vehicle for learning Azure by developing, deploying and testing the app there.

## Vision

Two goals of equal priority (details and milestones in [docs/project/roadmap.md](docs/project/roadmap.md)):

- **Goal A, finance app:** see cash and investments (stocks, ESOPs, pension fund, pillar 3a) across all banks and platforms in one place, grouped per platform, per category or by custom labels. Portfolio analysis, not transaction processing or cost control.
- **Goal B, Azure learning:** develop, deploy and test the app on Azure, learning basic Azure concepts along the way.

## Design Principles

- **Single owner** — no multi-tenancy, no user management UI.
- **Local-first today** — data lives in CSV files on the user's machine (`~/.finance-app/data/`); where data lives on Azure is an open choice (milestone G-B1).
- **Privacy by default** — account numbers and personal identifiers are masked in any analysis output.
- **Domain-driven** — business logic lives in a framework-free domain layer; infrastructure is pluggable.

---

## Documentation Index

### Project maintenance

| Document | Purpose | Changes when |
|---|---|---|
| **[docs/project/ideas.md](docs/project/ideas.md)** | Idea inbox: every high-level idea, with its state | A new idea comes up or an idea is accepted or rejected |
| **[docs/project/roadmap.md](docs/project/roadmap.md)** | Goals A and B with outcomes, non-goals and milestones | An idea is accepted or a milestone changes |
| **[docs/project/backlog.md](docs/project/backlog.md)** | The only backlog: every item, its goal, type, status and issue | Work is added, started or finished |

### Current state

| Document | Purpose | Changes when |
|---|---|---|
| **[docs/architecture.md](docs/architecture.md)** | Technical design: layers, packages, domain model, CSV format, configuration | Architecture changes |
| **[docs/adrs/](docs/adrs/)** | Architecture decision records | A significant decision is made |
| **[docs/project/changelog.md](docs/project/changelog.md)** | Shipped features | A feature is done |
| **[docs/ai-workflow.md](docs/ai-workflow.md)** | Interactive workflow: feature delivery sequence, rules by role | The interactive workflow changes |
| **[docs/agentic-workflow.md](docs/agentic-workflow.md)** | Automated pipeline: roles, enforcement, coordination contract | Pipeline roles, scopes or retry policy change |
| **[docs/document_map.md](docs/document_map.md)** | Where every document lives, work-item document rules, session lifecycle, naming | The document process changes |
| **[docs/work-items/](docs/work-items/)** | One folder per work item (`NNN-short-name`, NNN = issue number) | Each work item |

### Session continuity

| Document | Purpose | Changes when |
|---|---|---|
| **[docs/project/handover.md](docs/project/handover.md)** | Current state and next step for the next session | End of each session |
| **[docs/retro.md](docs/retro.md)** | Lessons learned | A generalizable lesson turns up |
| **[docs/journal/](docs/journal/)** | Session log, one file per month | End of each session |

### History

| Location | Contents |
|---|---|
| **[archive/](archive/)** | Superseded documents, including the former `.claude/context/` (PLAN, REQUEST, REVIEW, HANDOFF files) |
| **[ai/prompts/](ai/prompts/)** | Prompt scripts used in earlier agent sessions |
| **[ai/completed-plans/](ai/completed-plans/)** | PLAN files of features shipped before work items |
