# Design Review

**Issue:** #17  
**Status:** Closed — accepted changes applied to design.md

Record only; the live design is `design.md`.

## Alignment with requirements

- Requirements 1–16 are all covered by components 1–7.
- **Requirement 15 lists #17 among the items to move.** #17 has no artifacts yet, so its handoff is created at the new path. This is a deviation in wording only.
- **Requirement 4 (prompts) needs no code change.** All artifact paths in the prompts come from `$HANDOFF_FILE` and `$RESULT_FILE`. This was confirmed by grepping `orchestrate.sh`: no literal `docs/work-items` in lines 320–490.
- **Requirement 10 (write scopes) needs no change.** `policy.sh`, `role-guard.sh`, `stage-check.sh` and `settings/*.json` name no `docs/` or `pipeline/` paths; they deny only `src/`, `e2e/` and `.claude/`.

## Simplicity

- **One new variable (`PI`), no new mechanism.** The hooks are not changed.
- **The stricter pre-flight (component 2) goes beyond the requirements, and it stays.** Without it, a foreign item's dirty artifact would be hidden by the `pipeline/` exclusion and caught only by the commit guard, after a paid stage. Before the move, the same file under `docs/work-items/<other>/` was reported at pre-flight, so this keeps today's behaviour rather than adding new behaviour.
- **The suggestion of one global `pipeline/handoff.md` (raised by the human) was rejected.**
  - Each branch has its own copy, so parallel work stays invisible.
  - Appends at the end of the same file conflict at merge.
  - It grows the context of every agent.
  - The cross-branch status view is tracked as B-19 instead.

## Correctness / completeness

1. **The pre-flight regex was unanchored.** `(^| |/)$PIPELINE/…` also matches `src/…/pipeline/Foo.java`. It is now anchored on the porcelain path start (`^.. ` or `-> `, optional quote) plus `git rev-parse --show-prefix`. It was checked against sample porcelain lines: a foreign artifact and a `src/` file stay dirty; own artifacts, `.last_*`, `REQUEST_*` and quoted paths are ignored.
2. **The fake-claude test (6a) would have failed for the wrong reasons:**
   - The stub `request.md` was uncommitted, so pre-flight would report it as dirty.
   - The spec stage requires `requirements.md`.
   - The branch guard requires `feature/Test17`.
   - `log_cost` reads the agent's JSON output.

   All four are now in the test steps.
3. **The acceptance grep matched the new paths too**, because `work-items/<id>/handoff.md` matches under `pipeline/` as well. The check is narrowed to `docs/work-items/…`. Accepted exceptions are listed: the #16 and #17 records, and appended pipeline-log lines in moved handoffs (for example #13 line 57), which are history.
4. **`.claude/agents/project-guide.md` was incomplete in the design.** Its frontmatter description names `HANDOFF.md` and `WORKFLOW_STATE.json`, which are stale. It was added to component 7, together with `docs/backlog.md`.
5. **Checked, no change needed:**
   - `templates/handoff.md` contains no paths.
   - `escalate` messages use `$COST_FILE`.
   - `load_state` archives from `$STATE_FILE`, so it follows the move (requirement 8).
   - The relative-link depth `../../../docs/work-items/<id>/` from `pipeline/work-items/<id>/` is correct.

## Accepted changes applied to design.md

- Component 2: anchored the pre-flight regex with `PFX`, and added the reason.
- Component 7: added a `project-guide.md` row (including the frontmatter) and a `docs/backlog.md` row.
- Test approach 3: a narrowed grep, plus accepted exceptions.
- Test approach 6: the branch, the fake `claude` outputs (`requirements.md`, `result.json`, cost JSON), and committing the stub request first.

## ADR

None extracted. The docs/pipeline split is recorded in `docs/work-items.md` (requirement 14). The human may still promote it to an ADR (see design, "Related ADRs").

## Verdict

[ ] Approved  
[x] Approved with changes (listed above and applied)  
[ ] Needs revision

Still for the human to confirm: `code-review.md` stays in `docs/`; the rest of `pipeline/` stays as it is.
