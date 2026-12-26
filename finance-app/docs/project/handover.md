# Project Handover

**Last Updated:** 2026-12-25
**Active Work Item:** `None` (documentation restructure, on branch `feature/docs-devpod-scheme`)
**Current Phase:** `Testing`

## 1. Current State
- **Completed this session:**
  - Docs arranged by the devpod scheme; old → new paths in `docs/document_map.md` §5.
  - `orchestrate.sh`, agent rules, `tools/ai/` and their tests moved to the new paths.
- **In progress:**
  - Per [backlog.md](backlog.md): #13 Portfolio MVP, #8 documentation redesign.

## 2. Blockers & Open Questions
- `feature/PortfolioView` is not merged: its last review asked for changes, and `claude-101` has since shipped its own Portfolio view. Keep or drop it?

## 3. Immediate Next Step
1. Review and merge `feature/docs-devpod-scheme` into `claude-101`.
2. Run one small real work item through the pipeline; the new prompts have only been tested with a fake `claude`.
