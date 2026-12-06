# Design

**Issue:** #ISSUE_NUMBER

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

## Related ADRs

- None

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
| `pipeline/work-items/<id>/handoff.md` | Status and open items. Update after each stage. |
| `pipeline/work-items/<id>/cost.md` | Record approximate token usage for the stage. |
| `docs/adr/` | Read related ADRs before deciding. |

### Stage rules

- Agents must not edit live documents after they are approved, unless the human explicitly reopens them.
- Agent artifacts in `pipeline/work-items/<id>/` (`handoff.md`, `cost.md`, `result.json`, etc.) may be written freely.
- If an agent needs a clarification that changes requirements or design, stop and record the question in `handoff.md`.
- Do not duplicate content between a live document and its review record.

### Out of scope for agents

- Do not create or close GitHub issues.
- Do not push or merge branches.
