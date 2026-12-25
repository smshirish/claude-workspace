# Work Item: 008 - Part 2: Agentic redesign for documentation organization

**Status:** `In Progress`  
**Created:** 2026-12-05  
**Issue:** #8  
**Title:** Part 2: Agentic redesign for documentation organization

## 1. Objective

Update agent definitions and related setup files so that agents consistently follow the new work-items document structure (live documents vs review records, ADRs, and handoff as the single status file).

## 2. Context & Background

### Questions asked

- What should agents do with the new structure? → Follow it exactly as defined in `docs/work-items.md` and `docs/adr/README.md`.
- Where should the instructions live? → `.claude/agents/project-guide.md` plus a short “also read” note in each relevant agent settings file.
- How strict on conflicts? → Stop and record in `handoff.md`. Do not continue or re-decide.
- Who extracts ADRs? → Any design or design-review agent.
- How to treat old/archived work? → Agents ignore the archive by default. Extracting ADRs from the archive is a separate backlog item.
- Agent limits verified:
  - Do not modify live documents after approval (unless a human reopens them). Keep.
  - Do not create or close GitHub issues. Keep.
  - Agents may push branches by default so work is not lost. They must not merge branches.
  - Agent code may be updated only in the context of a GitHub issue and with human approval.

## Requirements

1. Agents must read only the live documents for a work item:
   - `requirements.md` as the single source of truth for what to build
   - `design.md` as the single source of truth for how to build
   - Linked ADRs under `docs/adr/`

2. Agents must read and write status and open items only in `handoff.md`.

3. Agents must treat review records (`requirements-review.md`, `design-review.md`) as historical. They must not duplicate content from the live documents into the reviews.

4. During design review, any design or design-review agent must extract significant decisions into `docs/adr/` and link them from `design.md` under “Related ADRs”.

5. If an agent finds an open item or a conflict with an accepted ADR, it must stop and record the issue in `handoff.md`. It must not continue or re-decide.

6. Agent definitions and setup files must be updated so the above behaviour is the default.

7. Instructions go in `.claude/agents/project-guide.md`, with a short “also read” note in each relevant agent settings file under `.claude/orchestration/settings/`.

8. Agents ignore files under `archive/` by default. Extracting ADRs from archived items is tracked as a long-term backlog item in `docs/backlog.md`.

9. Agent limits:
   - Agents must not modify live documents after they are approved (unless a human reopens them).
   - Agents must not create or close GitHub issues.
   - Agents may push branches by default so that work is not lost. Agents must not merge branches.
   - Agent code may be updated only in the context of a GitHub issue and with human approval.

## 3. Acceptance Criteria

- [ ] A clear list of the files that need updating is documented in `design.md`.
- [ ] The exact text to add to agent instructions is drafted and reviewed.
- [ ] The design is approved before any agent files are changed.

## 4. Constraints & Out of Scope

- Migrating existing `.claude/context/` files (handled separately under the archive note).
- Extracting ADRs from the archive (see `docs/backlog.md`).
- Creating or closing GitHub issues.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`.

## Original request

Part 2: Agentic redesign for documentation organization

### Request

Update agent definitions and related setup files so agents follow the new work-items document structure.

### Why

The documentation structure is now defined (live documents vs review records, ADRs, handoff as the single status file). Agents currently do not know about or follow this structure.

### Scope

- Design the changes needed to agent prompts / definitions and setup files.
- Agent code may be updated only in the context of a GitHub issue and with human approval.

### Success looks like

Agents consistently:
- Read only live documents (`requirements.md`, `design.md`) and linked ADRs.
- Read and write status / open items only in `handoff.md`.
- Treat review records as historical (no duplication).
- Extract significant decisions to `docs/adr/` during design review.
