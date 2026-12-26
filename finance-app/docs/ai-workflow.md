# Interactive Workflow

How a feature is delivered in an interactive Claude Code session, step by step with the human.
The automated pipeline is described in [agentic-workflow.md](agentic-workflow.md). Both use the same work-item documents, defined in [document_map.md](document_map.md).

## When to use which workflow

| Use | When |
|---|---|
| **Interactive** (this document) | Exploratory or small items, documentation or process work, design discussion, anything that needs human judgement at each step |
| **Automated** (`orchestrate.sh`, see [agentic-workflow.md](agentic-workflow.md)) | A feature with a settled request, run end to end by headless agents with enforced write scopes |

## Feature delivery sequence

Same stages as the pipeline: Spec → Requirements review → Design → Design review → Test → Dev → Code review → E2E.
The pipeline's optional skeleton stage (ADR-006) has no interactive step: the tests may reference types that do not exist yet, and Dev creates them.
Update `pipeline/work-items/<id>/handoff.md` after every step.
To see the items in flight on other branches, run `bin/status.sh`. It is read-only; use `--no-fetch` to skip `git fetch`.

```
0. Start      Pick a row in docs/project/backlog.md → create the GitHub issue → set Issue and
              status in-progress in the backlog → create docs/work-items/<id>/
              (documents), pipeline/work-items/<id>/ (handoff) and
              branch feature/<id> (<id> = NNN-short-name) → commit request.md + handoff.md
              → git push -u origin <branch> (so bin/status.sh shows the item)

1. Request    request.md — the original idea, in the user's words

2. Spec       request.md becomes the spec (live), raw request kept under "## Original request"
              → review → reviews/request-review.md (record)

3. Design     plan.md + test-plan.md (live) → review → reviews/plan-review.md and
              reviews/test-plan-review.md (records);
              extract significant decisions into docs/adrs/

4. Test       Unit and MockMvc tests from test-plan.md first, in src/test/java; present for review

5. Dev        Production code in src/main/java until all tests pass; one class at a time

6. Review     Code review against request.md and plan.md → reviews/code-review.md

7. E2E        Playwright specs in e2e/ against the running backend;
              screenshot capture in tools/screenshots/capture.mjs for UI features

8. Done       handoff.md fully checked; backlog row → done; changelog.md row added
              (product features); journal, retro and handover updated (document_map.md §1); the human merges the branch
```

Documentation-only or process work items skip steps 4–7.

## Rules by role

Rules are kept in one place each and are not copied here.

| Topic | Rules |
|---|---|
| Interaction style (plan first, one class at a time, tests first) | [.claude/rules/interaction.md](../.claude/rules/interaction.md) |
| Requirements and design | [.claude/rules/spec.md](../.claude/rules/spec.md) |
| Requirements and design reviews | [.claude/rules/doc-review.md](../.claude/rules/doc-review.md) |
| Unit tests | [.claude/rules/testing.md](../.claude/rules/testing.md) |
| Implementation | [.claude/rules/dev.md](../.claude/rules/dev.md) |
| Code review | [.claude/rules/reviewer.md](../.claude/rules/reviewer.md) |
| E2E tests and screenshots | [.claude/rules/e2e.md](../.claude/rules/e2e.md) |
| Thymeleaf UI conventions (`data-testid`) | [.claude/rules/thymeleaf-templates.md](../.claude/rules/thymeleaf-templates.md) |
| Build commands, stack, project map | [CLAUDE.md](../CLAUDE.md) |
| Token-optimisation rules | workspace `CLAUDE.md` (one level above `finance-app/`) |
