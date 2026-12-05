# Architecture Decision Records (ADRs)

Central log of significant design decisions that should outlive individual work items.

## When to write an ADR

Write an ADR when a decision is hard to reverse, affects more than the current feature, or would surprise a future agent who might otherwise redo or ignore it.

Simple test: *Would a future agent working on a related feature need to know this decision and its rationale?*

If yes → ADR. If it is only local to one work item → leave it in `design.md`.

## Format

Nygard-style: Title, Status, Context, Decision, Consequences.

## Numbering

Files are numbered sequentially: `0001-short-title.md`. Numbers are never reused.

## Lifecycle

- **Proposed** — written during design review
- **Accepted** — decision is in force
- **Superseded** — a later ADR replaces it (link both ways). Never edit an accepted ADR to change the decision.

## Process

1. During design review of a work item, extract significant decisions into proposed ADRs here.
2. Link the ADR from the work item’s `design.md` under “Related ADRs”.
3. When closing a work item, do a short check for any missed ADRs.
4. Future agents read this folder (or this README index) before making related decisions.

## Agent instructions (future work)

Minimal instructions for agents are in `agent-instructions.md`.

**Proposal (not yet applied):** When agents are updated, copy the contents of `agent-instructions.md` into `.claude/agents/project-guide.md` under a new “Architecture Decision Records” section. This keeps the shared guide as the single place agents look, without duplicating instructions in every agent settings file.

## Index

| Number | Title | Status | Work item |
|--------|-------|--------|-----------|
| | | | |

(Add new rows as ADRs are created.)
