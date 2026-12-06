# AI-Assisted Development Workflow

> **Note:** Feature documentation now lives under `docs/work-items/<id>/` (see `docs/work-items.md`). Live documents are `requirements.md` and `design.md`. Status and open items are in `handoff.md`. This document still describes the interactive style; the document layout has moved.

This project is built iteratively using LLM agents (Claude Code). This document describes the conventions, agent roles, and context files that make that workflow repeatable.

---

## Context Files

| File | Purpose | Changes when |
|---|---|---|
| `finance-app/CLAUDE.md` | Tool rules, lean build commands, testing constraints — auto-loaded by Claude Code | Tool conventions change |
| `finance-app/README.md` | Product vision and doc index | Vision changes |
| `finance-app/docs/` (this folder) | Architecture, project plan, this workflow doc | Each doc has its own cadence |
| `docs/work-items/<id>/handoff.md` | Live status and open items | After every agent session |
| `docs/work-items/<id>/requirements.md` | Live requirements | During requirements work |
| `docs/work-items/<id>/design.md` | Live design | During design work |
| `docs/work-items.md` | Document structure rules | When the process changes |
| `.claude/agents/project-guide.md` | Short agent rules (document structure) | When agent rules change |

---

(The rest of the original interactive workflow description remains below for reference. Prefer the work-items structure.)
