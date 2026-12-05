# Design

**Issue:** #ISSUE_NUMBER  
**Status:** Draft | Review closed — this document is current

## Open items

(Short links only. Remove once resolved. Agents check this section.)

- None

## Overview

High-level approach.

## Components

- ...

## Data flow / behaviour

...

## Test approach

- Unit
- Integration / MockMvc
- E2E

## Risks / open questions

- ...

## Agentic instructions

Guidelines for how agents should use the documents in this work item.

### Document usage

| Document | How agents should use it |
|----------|--------------------------|
| `request.md` | Read for original intent. Do not modify. |
| `requirements.md` | Treat as the single source of truth for what to build. Do not read the review unless linked from Open items. |
| `requirements-review.md` | Historical record only. Do not read unless explicitly linked. |
| `design.md` | Treat as the single source of truth for how to build. |
| `design-review.md` | Historical record only. Do not read unless explicitly linked. |
| `handoff.md` | Update status after each stage. |
| `cost.md` | Record approximate token usage for the stage. |

### Stage rules

- Agents must not edit live design & implementation documents after they are approved, unless the human explicitly reopens them.
- Agent artifacts (`handoff.md`, `cost.md`, `result.json`, etc.) may be written freely.
- If an agent needs a clarification that changes requirements or design, stop and record the question in `handoff.md` instead of proceeding.
- Do not duplicate content between a live document and its review record.

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not push or merge branches.
