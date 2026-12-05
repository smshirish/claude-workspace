# Design

**Issue:** #8

## Overview

Add concise agent instructions so that every agent follows the work-items document structure by default. The instructions live in the shared project guide and are referenced from individual agent settings.

## Components

1. **`.claude/agents/project-guide.md`**
   - Add a new section “Document structure and agent rules”.
   - Content is taken from the requirements (live documents, handoff, ADR extraction, limits).

2. **Agent settings files** under `.claude/orchestration/settings/`
   - Add a short “also read” note that points to the new section in `project-guide.md`.
   - Do not duplicate the full rules.

3. **No other files**
   - Do not change agent implementation code in this work item.
   - Do not create new agent files.

## Data flow / behaviour

- Agent starts work on a feature → reads `requirements.md`, `design.md`, and any linked ADRs.
- Status and open items are read from / written to `handoff.md` only.
- During design review → extract significant decisions to `docs/adr/` and link them.
- Conflict with accepted ADR or open item → stop and record in `handoff.md`.
- Agent may push the branch so work is not lost. Agent must not merge.
- Agent code changes are allowed only in the context of an issue and with human approval.

## Files to update

| File | Change |
|------|--------|
| `.claude/agents/project-guide.md` | Add document-structure rules section |
| `.claude/orchestration/settings/*.settings.json` | Add short “also read project-guide.md” note |

## Related ADRs

- None yet

## Test approach

- Manual review of the updated guide and settings files.
- Confirm the rules match the accepted requirements.

## Risks / open questions

- None. Scope is limited to documentation and settings notes.

## Agentic instructions

(For the agents that will later implement this design.)

- Read only the live documents and linked ADRs.
- Use `handoff.md` for status and open items.
- Do not modify live documents after approval unless a human reopens them.
- Push is allowed; merge is not.
