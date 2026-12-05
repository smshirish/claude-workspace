# Request

**Issue:** #TBD (Part 2: Agentic redesign for documentation organization)

## Original request

Update the agent definitions and other setup files to make sure that the new document structure is adhered to.

### Context

The documentation redesign (work-items structure, live vs record documents, ADRs, handoff as the single status file) is complete.

Agents must now follow this structure so that:
- They read only live documents (`requirements.md`, `design.md`) and linked ADRs.
- Status and open items are read from and written to `handoff.md` only.
- Review records are treated as historical and not duplicated.
- Significant decisions are extracted to `docs/adr/` during design review.

This work item is for designing and later applying the necessary updates to agent definitions and related setup files. Do not change agent code until this design is approved.
