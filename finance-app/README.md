# Finance App

A single-owner personal finance web application that gives a consolidated, mostly static view of cash and investments across banks and platforms. It is also the vehicle for learning Azure by developing, deploying and testing the app there.

## Vision

Two goals of equal priority (details and milestones in [docs/goals.md](docs/goals.md)):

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
| **[docs/ideas.md](docs/ideas.md)** | Idea inbox: every high-level idea, with its state | A new idea comes up or an idea is accepted or rejected |
| **[docs/goals.md](docs/goals.md)** | Goals A and B with outcomes, non-goals and milestones | An idea is accepted or a milestone changes |
| **[docs/backlog.md](docs/backlog.md)** | The only backlog: every item, its goal, type, status and issue | Work is added, started or finished |

### Current state

| Document | Purpose | Changes when |
|---|---|---|
| **[docs/architecture.md](docs/architecture.md)** | Technical design: layers, packages, domain model, CSV format, configuration | Architecture changes |
| **[docs/adr/](docs/adr/)** | Architecture decision records | A significant decision is made |
| **[docs/features.md](docs/features.md)** | Shipped features | A feature is done |
| **[docs/ai-workflow.md](docs/ai-workflow.md)** | Interactive workflow: feature delivery sequence, rules by role | The interactive workflow changes |
| **[docs/agentic-workflow.md](docs/agentic-workflow.md)** | Automated pipeline: roles, enforcement, coordination contract | Pipeline roles, scopes or retry policy change |
| **[docs/work-items.md](docs/work-items.md)** | Work-item document rules: live documents, review records, handoff | The document process changes |
| **[docs/work-items/](docs/work-items/)** | One folder per work item (issue number) | Each work item |

### History

| Location | Contents |
|---|---|
| **[archive/](archive/)** | Superseded documents, including the former `.claude/context/` (PLAN, REQUEST, REVIEW, HANDOFF files) |
| **[ai/prompts/](ai/prompts/)** | Prompt scripts used in earlier agent sessions |
| **[ai/completed-plans/](ai/completed-plans/)** | PLAN files of features shipped before work items |
