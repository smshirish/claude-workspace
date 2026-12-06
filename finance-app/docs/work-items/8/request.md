# Request

**Issue:** #8 — Part 2: Agentic redesign for documentation organization

## Request

Update agent definitions and related setup files so agents follow the new work-items document structure.

## Why

The documentation structure is now defined (live documents vs review records, ADRs, handoff as the single status file). Agents currently do not know about or follow this structure.

## Scope

- Design the changes needed to agent prompts / definitions and setup files.
- Agent code may be updated only in the context of a GitHub issue and with human approval.

## Success looks like

Agents consistently:
- Read only live documents (`requirements.md`, `design.md`) and linked ADRs.
- Read and write status / open items only in `handoff.md`.
- Treat review records as historical (no duplication).
- Extract significant decisions to `docs/adr/` during design review.
