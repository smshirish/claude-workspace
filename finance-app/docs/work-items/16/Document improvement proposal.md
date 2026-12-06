# Project Documentation Improvement Proposal

## Purpose

Review the project documentation strategy so it captures the full project lifecycle and supports both equally important goals:

1. Build a finance application for a consolidated, mostly static view of the user's portfolio.
2. Learn Azure fundamentals by developing, deploying, and testing the application there.

The product goal includes seeing cash across bank accounts and platforms, viewing investments such as stocks, ESOPs, pension funds, and Swiss pillar 3a holdings, and grouping investments by platform or user-defined labels. The application is intended for portfolio visibility and analysis rather than transaction processing or cost control.

## Current assessment

The project has a solid feature-documentation foundation. The separation between live requirements and design, review records, and the status handoff is useful and should remain.

| Project phase | Current documentation | Assessment |
|---|---|---|
| Product goals and success measures | `project-initiation-goal.md`, `README.md` | The two goals are present, but the initiation document is not clearly established as the indexed source of truth. |
| Roadmap and prioritization | `docs/projectplan.md`, `docs/backlog.md` | Product features are tracked, but Azure learning outcomes and milestones are not clearly tracked alongside them. |
| Feature discovery and requirements | `request.md`, `requirements.md`, `requirements-review.md` templates | A useful, lightweight feature-level flow. |
| Design and durable decisions | `design.md`, `design-review.md`, `docs/adr/` | Good separation between feature-specific design and decisions that should outlive a feature. |
| Implementation and verification | `docs/agentic-workflow.md`, work-item handoffs | Unit tests, review, and E2E testing are represented. |
| Release and deployment | No clear project-level home | Deployment, release checks, environment configuration, and rollback are not captured as a coherent workflow. This is a gap for the Azure learning goal. |
| Operations and maintenance | Partial setup and security guidance in `docs/architecture.md` | No clear runbook covers cloud operations, monitoring, backups and restore, or cost awareness. |
| Documentation index and process guidance | `README.md`, `docs/ai-workflow.md`, `docs/work-items.md` | These need reconciliation. `docs/ai-workflow.md` is effectively a stub, and the README index points to the old `.claude/context/` structure. |

There is also a process inconsistency: `docs/work-items.md` includes requirements review in the normal sequence, while `docs/agentic-workflow.md` describes spec → unit test → dev → reviewer → E2E. Clarify whether requirements review is a required manual gate, optional, or part of the spec stage, and align the handoff checklist with that decision.

## Proposed documentation structure

Keep the feature documents and add only a small number of project-level documents with clear responsibilities:

1. **Project charter** — State both goals, success measures, and non-goals. Promote `project-initiation-goal.md` into the indexed project documentation rather than maintaining a second version.
2. **Roadmap** — Track finance capabilities and Azure learning outcomes together, while keeping their milestones distinguishable.
3. **Architecture and ADRs** — Continue using `docs/architecture.md` and `docs/adr/` for the system design and durable technical decisions.
4. **Feature work items** — Retain the request → requirements → design → implementation/testing/review/E2E flow, with `handoff.md` as the source for current status. Avoid turning each feature folder into a permanent operations manual.
5. **Azure learning and deployment guide** — Document the learning sequence and deployment setup in one place. Keep service choices open until they are needed; record selected durable designs in architecture or ADRs.
6. **Operations runbook** — As the Azure setup is implemented, document repeatable deploy and rollback, configuration and secrets, logging and monitoring, backup and restore, and cost checks.

Feature requirements should focus on finance product behavior and acceptance criteria. Azure deployment milestones should state their learning outcomes so the work advances both goals rather than becoming unrelated infrastructure work.

## Suggested implementation path

1. Establish the charter and documentation index as the source of truth.
2. Reconcile the documented feature sequence, pipeline stages, and handoff checklist.
3. Add a roadmap that makes Azure learning milestones visible alongside product work.
4. Document Azure deployment and operations as those parts of the setup are selected and implemented.
5. Use the Portfolio work item as a test of the clarified flow, including E2E and any eventual deployment or release steps.

## Acceptance criteria

- Both project goals are stated clearly and treated as equally important.
- The product goal reflects consolidated cash and investment visibility, platforms and investment types, custom labels, and the static-analysis emphasis.
- The main documentation index points to the current project documents and does not direct readers to superseded structures.
- The feature-documentation process and automated pipeline describe compatible stages, including the status of requirements review.
- Product and Azure learning milestones can be tracked without duplicating feature requirements.
- The project has an identified home for Azure deployment guidance and operational procedures as they are developed.
- The Portfolio work item can follow the clarified workflow without adding deployment or operations details to its feature requirements unnecessarily.
