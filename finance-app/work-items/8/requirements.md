# Requirements

**Issue:** #8  
**Title:** Part 2: Agentic redesign for documentation organization

## Summary

Update agent definitions and related setup files so that agents consistently follow the new work-items document structure (live documents vs review records, ADRs, and handoff as the single status file).

## Questions asked

- What should agents do with the new structure? → Follow it exactly as defined in `docs/work-items.md` and `docs/adr/README.md`.
- Should we change agent code now? → No. This work item is design only. Implementation happens after the design is approved.
- Where should the instructions live? → Preferred location is `.claude/agents/project-guide.md` (already noted as future work).

## Requirements

1. Agents must read only the live documents for a work item:
   - `requirements.md` as the single source of truth for what to build
   - `design.md` as the single source of truth for how to build
   - Linked ADRs under `docs/adr/`

2. Agents must read and write status and open items only in `handoff.md`.

3. Agents must treat review records (`requirements-review.md`, `design-review.md`) as historical. They must not duplicate content from the live documents into the reviews.

4. During design review, agents must extract significant decisions into `docs/adr/` and link them from `design.md` under “Related ADRs”.

5. Agent definitions and setup files must be updated so the above behaviour is the default (design only in this work item).

6. The preferred place for the new instructions is `.claude/agents/project-guide.md`. Other setup files may reference it.

## Acceptance criteria

- [ ] A clear list of the files that need updating is documented in `design.md`.
- [ ] The exact text to add to agent instructions is drafted and reviewed.
- [ ] The design is approved before any agent files are changed.

## Out of scope

- Actually modifying agent code or prompts in this work item.
- Migrating existing `.claude/context/` files (handled separately under the archive note).
- Creating or closing GitHub issues.

## Notes for agents

This is the live requirements document. Treat it as the single source of truth. Status and open items live in `handoff.md`.
