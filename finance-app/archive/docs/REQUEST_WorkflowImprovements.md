# Request: Agentic Workflow Improvements

Status: APPROVED — 2026-12-05. Branch: `workflow-design`.
Scope: `.claude/orchestration/orchestrate.sh`, `.claude/orchestration/settings/*`, `.claude/rules/*`, `docs/agentic-workflow.md`.

## 1. Goal

**Primary: lower dollar cost per feature.** Wall-clock time is secondary.

Constraints (must keep — these are the reasons the per-stage process design exists, see `agentic-workflow.md` §1):

| # | Guarantee | Current mechanism |
|---|---|---|
| G1 | Hard permission walls (Dev ≠ tests, Test ≠ prod code, Reviewer read-only, only orchestrator commits) | per-process `--settings <role>.settings.json` `permissions.deny` |
| G2 | Clean context per stage | new process per stage |
| G3 | Unattended runs | plain bash driver, `claude -p` |
| G4 | Per-stage model choice + cost log | `AGENT_MODEL` map, `log_cost()` |

Model mapping stays as-is (Sonnet for spec/test/dev/e2e, Haiku for reviewer). Cost savings must come from elsewhere.

## 2. Evidence (from `COST_*.md`)

| Feature | Notable | Cost |
|---|---|---|
| AsOfDateVersioning (2026-12-05) | dev attempt 1: 6k output tok, **$3.52** in 98 s — cost not explained by logged columns | spec $0.78, test $1.43, dev ×3 $4.35 |
| AsOfDateVersioning | dev attempts 2–3 spent on a **test defect** (C-7 stub returned `List`, plan says `ImportResult`); Dev cannot edit tests → 3 retries → escalation | ~$0.83 wasted |
| D_AsOfDate | 3 review rounds; each round = reviewer + test + dev ≈ $2.5–2.9 | ~$10.4 total |
| C_FilteredTotal | reviewer (Haiku) $0.52–0.61/round — more than Dev ($0.16–0.23) | — |

Observed in the AsOfDateVersioning run:
- Run aborted before spending: request file expected at `.claude/context/REQUEST_<F>.md`, but `requirements-agent` writes `pipeline/REQUEST_<F>.md`.
- Run blocked by stale `pipeline/WORKFLOW_STATE.json` from a finished feature (C).
- Spec stage passed ($0.78) then `git commit` failed (no git identity) → exit 128, uncommitted stage output.
- After escalation there is no way to resume at Reviewer: any re-run (even `--force`) re-executes Unit Test + Dev. Had to run a hand-trimmed copy of the script.
- `git add -A` would sweep unrelated working-tree edits into stage commits; the orchestrator also checks out branches in the user's working tree.
- Cost log: `cache_creation_input_tokens` not recorded; `**Total cost**` line written mid-table by the EXIT trap, later rows fall outside it.

## 3. Requirements

### FR-1: Pre-flight checks (fail before spending tokens)
Before any agent call, verify and fail with a fix-it message:
- request file found (accept `pipeline/REQUEST_<F>.md` **or** `.claude/context/REQUEST_<F>.md`; one canonical location going forward);
- `git config user.name/user.email` set;
- working tree clean (or explicitly isolated, see FR-6);
- `WORKFLOW_STATE.json` absent, for this feature, or for a different feature at stage `done` (treat as stale, archive it, continue);
- `claude`, `jq`, `mvn` on PATH.

### FR-2: Resume from last completed stage
- Re-running `orchestrate.sh <F>` continues from the stage after the last committed one, including after exit 2 (escalation) and after a failed commit.
- Add `--from <stage>` to start at an explicit stage without re-running earlier ones.
- `--force` remains only for overriding the checkpoint validation.

### FR-2a: Launch an individual stage by flag
- `--stage <spec|unit_test|dev|reviewer|e2e>` runs exactly that one stage (same prompt, model, settings file, `RESULT.json` contract, cost logging and stage commit as in a full run), then exits.
- Exit code reflects that stage's result (0 PASS, 1 FAIL, 2 escalation inside the stage's own retry loop).
- `reviewer` keeps its internal review→test→dev loop; `--stage reviewer --no-loop` runs a single review pass only.
- Checkpoint validation still applies (the stage's prerequisites must be committed, e.g. `reviewer` requires a committed dev stage); `--force` overrides.
- `WORKFLOW_STATE.json` is updated as in a full run, so a later plain re-run (FR-2) resumes correctly after the stage.
- Mutually exclusive with `--from`.

### FR-3: Route test defects back to the Test agent
- Dev's `RESULT.json` may report `{"result":"TEST_DEFECT","tests":[...],"summary":"file:line — reason"}`.
- Orchestrator then runs `unit-test-agent` once with that report, commits, and re-runs Dev — instead of spending remaining Dev retries.
- Does not loosen G1: Dev still cannot edit `src/test/**`.

### FR-4: Cost visibility
- Log `cache_creation_input_tokens` per call.
- Total line always at the end of the file (recompute, don't append mid-table).
- Per-feature spend budget (e.g. `MAX_COST_USD`, default $10): stop and escalate when exceeded.

### FR-5: Evaluate single-session + hooks design (decision required, not yet chosen)
> Decided 2026-12-05: single-session not adopted (archived on `archive_notmerged_fr5_single_session`); the hook and diff backstop are integrated into `orchestrate.sh`. See `docs/FR5_SingleSessionHooks.md` §0.
Alternative to one-process-per-stage: one orchestrating session invoking role subagents, with walls enforced by hooks.
- **PreToolUse** hook (not PostToolUse — Post fires after the write has happened) inspects the calling subagent's type and the target path; denies e.g. dev-agent `Edit|Write` on `src/test/**`. Hooks are evaluated by the harness, not the model — this addresses the objection in `agentic-workflow.md` §1 that sub-agents "share the parent's permission grant".
- Backstop: after each stage, `git diff --name-only` checked against the role's allowed paths (catches writes via Bash).
- Bash scope: equivalent of today's per-role `allow` list must be enforced by the hook.
- Must still satisfy G2 (subagents start with fresh context), G3 (session launched headless), G4 (`model:` per subagent; cost per subagent must remain attributable).
- Deliverable: a measured comparison on one small feature — cost per stage, total cost, walls verified by a deliberate violation test per role.
- Hypothesis to test: savings come from cache reuse across stages (shared system prompt/CLAUDE.md) and from avoiding per-process start-up cost.

### FR-6: Git isolation — REJECTED (keep it simple)
Single checkout stays. FR-1's clean-working-tree pre-flight is the only protection against `git add -A` sweeping unrelated edits.

## 4. Acceptance Criteria

| ID | Criterion |
|---|---|
| AC-1 | With git identity unset, the run exits non-zero before any `claude -p` call; message names the fix. |
| AC-2 | With a `done` state file for another feature present, the run archives it and proceeds. |
| AC-3 | After a Dev escalation (exit 2) and a manual fix commit, re-running starts at Reviewer; COST log shows no new unit-test/dev rows for the prior stages. |
| AC-4 | `--from reviewer` skips Spec/Test/Dev. |
| AC-4a | `--stage reviewer` runs only the review stage (plus its loop); COST log gains reviewer rows only (and loop rows if changes requested); no e2e row; state file shows `reviewer`. |
| AC-4b | `--stage e2e` with no committed reviewer approval exits non-zero before any `claude -p` call unless `--force` is given. |
| AC-4c | `--stage dev --from reviewer` is rejected with a usage error. |
| AC-5 | Dev reporting `TEST_DEFECT` triggers exactly one unit-test-agent call, then Dev; Dev attempt count is not consumed by the defect. |
| AC-6 | COST log has a cache-creation column and exactly one Total line, at the end, equal to the sum of all rows. |
| AC-7 | Exceeding `MAX_COST_USD` exits 2 with the running total. |
| AC-8 | FR-5 comparison report exists with per-stage costs for both designs and a pass/fail wall-violation test per role. |

## 5. Out of Scope

| Item | Reason |
|---|---|
| Changing model per role | User decision: keep current mapping. |
| Parallel stages / wall-clock optimisation | Cost is the priority. |
| Auto-merge / push | Existing design decision (manual). |
| E2E failure auto-routing | Not raised; keep manual. |

## 6. Decisions (2026-12-05)

- FR-6 worktree isolation: **rejected** — keep single checkout; rely on clean-tree pre-flight.
- FR-5: diff backstop for Bash writes in the hooks design is **accepted**.
- FR-4 budget default: **`MAX_COST_USD=10`** per feature.
