# Architecture Decision Records (ADRs)

Central log of significant design decisions that should outlive individual work items.

## When to write an ADR

Write an ADR when a decision is hard to reverse, affects more than the current feature, or would surprise a future agent.

Simple test: *Would a future agent working on a related feature need to know this decision and its rationale?*

If yes → ADR. If only local to one work item → leave it in `design.md`.

## Format

Nygard-style: Title, Status, Context, Decision, Consequences.

## Numbering

Files are numbered sequentially: `0001-short-title.md`. Numbers are never reused.

## Lifecycle

- **Proposed** — written during design review
- **Accepted** — decision is in force
- **Superseded** — a later ADR replaces it. Never edit an accepted ADR to change the decision.

## Process

1. During design review, extract significant decisions into proposed ADRs here.
2. Link the ADR from the work item’s `design.md` under “Related ADRs”.
3. Future agents read this folder before making related decisions.

Closing check is optional and rare.

## Agent instructions (future work)

Minimal instructions are in `agent-instructions.md`.

**Proposal:** When agents are updated, copy them into `.claude/agents/project-guide.md` under a new “Architecture Decision Records” section.

## Index

| Number | Title | Status | Work item |
|--------|-------|--------|-----------|
| [0004](0004-command-output-log-and-excerpt.md) | Command output goes to a log; the context gets an excerpt | Accepted | #24 |

(Add new rows as ADRs are created.)
