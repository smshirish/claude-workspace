# Design

**Issue:** #8

## Overview

Add concise agent instructions so that every agent follows the work-items document structure by default. The instructions live in the shared project guide, are referenced from agent settings, the agent-specific rule files under `.claude/rules/` are updated, and the existing documentation that still describes the old layout is updated.

## Components

1. **`.claude/agents/project-guide.md`**
   - Add a new section “Document structure and agent rules”.
   - Content is taken from the requirements (live documents, handoff, ADR extraction, limits).
   - This short section is what single-step agents need. They do not need the full workflow docs.

2. **Agent rule files** under `.claude/rules/`
   - Update each rule file so it references the new work-items structure instead of the old `.claude/context/PLAN_*.md` paths.
   - Keep the files short. Do not duplicate the full rules; point to the project guide where possible.

3. **Agent settings files** under `.claude/orchestration/settings/`
   - Add a short “also read” note that points to the new section in `project-guide.md`.
   - Do not duplicate the full rules.

4. **Existing documentation that still describes the old layout**
   - `CLAUDE.md` — update the Context Files and Agentic Pipeline sections to point at `work-items/` and `docs/work-items.md`. Add short links to `docs/agentic-workflow.md` and `docs/ai-workflow.md` so agents can discover them when needed. These links are pointers only; they do not cause the files to be auto-loaded.
   - `docs/agentic-workflow.md` — update references from `.claude/context/PLAN_*.md` to the new work-items structure.
   - `docs/ai-workflow.md` — update the Context Files table and sequence to match the new structure.

5. **No other files**
   - Do not change agent implementation code (orchestration scripts) in this work item.
   - Do not create new agent files.

## Data flow / behaviour

- Single-step agent → reads the short document-structure section in `project-guide.md` (or its own rule file). Does not load the full workflow docs.
- Agent that needs pipeline details → follows the link in `CLAUDE.md` to `docs/agentic-workflow.md` or `docs/ai-workflow.md` only when required.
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
| `.claude/rules/*.md` | Update to reference work-items structure instead of old PLAN_ paths |
| `.claude/orchestration/settings/*.settings.json` | Add short “also read project-guide.md” note |
| `CLAUDE.md` | Update Context Files and pipeline sections to new structure; add discoverable links to workflow docs (not auto-loaded) |
| `docs/agentic-workflow.md` | Update PLAN_ / context references to work-items |
| `docs/ai-workflow.md` | Update Context Files table and sequence |

## Related ADRs

- None yet

## Test approach

- Manual review of the updated guide, rule files, settings files, and the three existing docs.
- Confirm no remaining references to the old `.claude/context/PLAN_*.md` paths in active documents.
- Confirm `CLAUDE.md` links to the workflow docs but does not force them to be loaded.

## Risks / open questions

- None. Scope is limited to documentation, rule files, and settings notes.

## Agentic instructions

(For the agents that will later implement this design.)

- Read only the live documents and linked ADRs.
- Use `handoff.md` for status and open items.
- Single-step agents read only the short document-structure section; they do not load the full workflow docs.
- Do not modify live documents after approval unless a human reopens them.
- Push is allowed; merge is not.
