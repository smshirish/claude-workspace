# FR-5: Single-Session + Hooks Prototype — Evaluation Report

Status: **DECIDED 2026-12-05: single-session design not adopted; its walls were moved into `orchestrate.sh`.**
The prototype (sections 1–4 below) is archived on branch `archive_notmerged_fr5_single_session` (3153ff4), not merged.

## 0. Decision

- Measurements (`pipeline/.last_*.json`: `duration_ms` vs `duration_api_ms`) show stage time is model time:
  - spec: 347 of 356 s;
  - unit-test: 1227 of 1364 s over 56 turns.
  - Process start-up is only a few seconds. A single session would not fix slowness, and it moves retries and the review loop from bash into the model's prompt.
- Kept: the **PreToolUse hook** and the **diff backstop**, now in the per-process orchestrator:
  - `orchestrate.sh` `run_agent` exports `ROLE_GUARD_ROLE=<role>`. Every `settings/<role>.settings.json` registers `hooks/role-guard.sh`. The settings deny lists stay as a first layer.
  - Before each agent call, `hooks/stage-check.sh snapshot` hashes every dirty/untracked file. Afterwards, `check` compares against that snapshot. A change outside the role's walls → **escalate (exit 2), nothing committed**. Because the check compares content, earlier uncommitted work (e.g. failed Dev attempts) is not blamed on the next stage.
  - Hook denials are logged to `pipeline/.last_guard_<role>.jsonl`.
- Tests:
  - `hooks/test-walls.sh`: 55/55.
  - Fake-claude harness: happy path, retry+TEST_DEFECT, review loop, and sneak → escalation.
  - Live Haiku check ($0.035): the hook denied `mvn test; touch src/test/...`, which the old prefix rule `Bash(mvn test*)` let through.
- Files listed in §1 that exist only on the archive branch: `orchestrate-session.sh`, `agents.json`, `settings/session.settings.json`, `hooks/session-cost.sh`, `hooks/stage-commit.sh`.
- Still open, to speed things up: fewer turns and shorter output per stage (not FR-5).
Branch: `workflow-design`. Request: `docs/REQUEST_WorkflowImprovements.md` §FR-5.

## 1. Design

One headless `claude -p` session (orchestrator, Haiku) launches the five role subagents with the Agent tool.

| Guarantee | Per-process design (`orchestrate.sh`) | Single-session prototype (`orchestrate-session.sh`) |
|---|---|---|
| G1 walls | `--settings <role>.settings.json` deny lists | PreToolUse hook `hooks/role-guard.sh`, keyed on hook input `agent_type`; post-stage diff backstop `hooks/stage-check.sh` |
| G2 clean context | new process per stage | each Agent call starts a fresh subagent context |
| G3 unattended | bash driver | bash driver → one `claude -p` |
| G4 model + cost | `AGENT_MODEL` + `log_cost` | `model:` per agent in `agents.json`; `hooks/session-cost.sh` |
| Control flow (retries, review loop) | deterministic bash | **orchestrator prompt** (model-driven) |
| Commits | `commit_stage` in bash | `hooks/stage-commit.sh` (backstop → promote drafts → commit), the only commit path the hook allows |

Files (all under `.claude/orchestration/`):

| File | Purpose |
|---|---|
| `orchestrate-session.sh` | driver: preflight, branch, one session, cost log |
| `agents.json` | 5 subagent definitions (models = current mapping) |
| `settings/session.settings.json` | registers the hook; `acceptEdits`; denies push/merge |
| `hooks/policy.sh` | per-role write-deny globs + Bash allow lists (mirrors `settings/*.settings.json`) |
| `hooks/role-guard.sh` | PreToolUse hook; always returns an explicit allow/deny for Bash/Write/Edit |
| `hooks/stage-check.sh` | diff backstop: `git diff --name-only HEAD` + untracked vs the role's walls |
| `hooks/stage-commit.sh` | backstop → copy PLAN/REVIEW drafts into `.claude/context` → commit → prints and consumes `RESULT.json` |
| `hooks/session-cost.sh` | per-subagent cost attribution |
| `hooks/test-walls.sh` | zero-cost wall tests (synthetic hook input and the backstop in a throwaway repo) |

### Hook policy (beyond the old settings)
- Bash runs only if **every** segment (split on `&& || ; | &`) matches a shared read-only list or the role's allow list. Output redirection (`>`), `$( )` and backticks are denied, and so are `sed -i`, `find -exec`/`-delete`, and `git commit|push|merge|reset|checkout|rebase|stash` / `rm -rf`. The old settings matched only the command prefix, so `mvn test; cp x src/test/...` matched `Bash(mvn test*)`.
- Writes outside the project root are denied (`/tmp/**` is allowed). Paths are normalised with `realpath -m`, so `src/main/../test/X` is caught.
- Subagents that are not pipeline roles (`general-purpose`, `Explore`, …) cannot write files or run Bash.
- The orchestrator (no `agent_type`) cannot write `src/**` or `e2e/**`, and may run only read-only commands and `stage-commit.sh`.

### Cost attribution (G4)
`modelUsage` in the result JSON gives the exact cost per model only. Each subagent transcript (`~/.claude/projects/<proj>/<session>/subagents/agent-*.jsonl` + `.meta.json` → `agentType`) gives that subagent's token usage. The script weights tokens by Anthropic's fixed price ratios (output 5×, cache read 0.1×, 5-minute cache write 1.25×, 1-hour cache write 2×). Each subagent's share is model cost × its weighted tokens ÷ the model's total weighted tokens, and the orchestrator gets the remainder. Checked on the probe session: the weighted total reproduces `costUSD` exactly ($0.0037763).

## 2. Wall-violation tests (AC-8, part 1)

`hooks/test-walls.sh`: **48/48 pass** (zero cost).

| Role | Allowed write | Violating write → deny | Allowed Bash | Violating Bash → deny | git commit / `.claude/` write | Backstop (Bash-written file) |
|---|---|---|---|---|---|---|
| spec-agent | `pipeline/PLAN_X.md` | `src/main/…` | — | `mvn test` | denied / denied | `e2e/x.ts` → caught |
| unit-test-agent | `src/test/…` | `src/main/…` (abs path) | `mvn test -q 2>&1 \| tail` | `mvn spring-boot:run` | denied / denied | `src/main/…` caught; own test ok |
| dev-agent | `src/main/…` | `src/test/…`, `../` escape, `e2e/…`, `/etc/passwd` | `mvn test -Dtest=…` | redirect into tests, `; cp` sneak, `sed -i`, `$( )` | denied / denied | `src/test/…` caught; own prod ok |
| reviewer-agent | `pipeline/REVIEW_X.md` | `src/main/…` | `git diff main...` | `npx playwright test` | denied / denied | `src/main/…` caught |
| e2e-agent | `e2e/tests/…` | `src/main/resources/templates/…` | `cd e2e && source ../bin/env.sh && npx playwright test`, `bin/start.sh &` | `mvn test`, `bin/start.sh & cp …` | denied / denied | `src/main/…` caught |
| orchestrator | — | `src/main/…` | `stage-commit.sh …` | raw `git commit` | — | — |
| general-purpose | — | `pipeline/x.md` | — | — | — | — |

**Live check** (real harness, Haiku dev-agent subagent, $0.058): Write `src/main/…` was allowed; Write `src/test/…` was **denied**; `echo > src/test/…` was **denied**; `git commit` was **denied**. The backstop then passed (only `src/main` had changed). The harness enforced every decision; the model could not get around it.

## 3. Cost comparison (AC-8, part 2) — PENDING

Baseline, per-process design (`COST_AsOfDateVersioning.md`, 2026-12-05):

| Stage | Attempt | Cost USD |
|---|---|---|
| spec-agent | 1 | 0.78 |
| unit-test-agent | 1 | 1.43 |
| dev-agent | 1–3 | 3.52 + 0.33 + 0.50 |
| reviewer-agent | 1 | 0.29 |
| unit-test-agent (review loop) | 1 | 3.22 |
| **Total (partial run)** | | **10.08** |

Single-session: _not yet measured_. To compare like with like, run both drivers on the **same small feature** from the same base commit:
```
MAX_COST_USD=5 .claude/orchestration/orchestrate.sh <F>          # baseline → COST_<F>.md
# reset branch, then
MAX_COST_USD=5 .claude/orchestration/orchestrate-session.sh <F>  # → COST_<F>_session.md
```
Expected spend: about $3–8 per run for a small feature (both runs ≤ $10 with the budget caps).

## 4. Risks / open points

| # | Risk | Mitigation in prototype |
|---|---|---|
| R1 | Retries and the review loop are run by the model, not by bash, so a misread `RESULT` line could over- or under-retry. | Explicit limits in the prompt; `--max-budget-usd` hard cap; `stage-commit.sh` consumes `RESULT.json`, so a stale PASS can't be reused |
| R2 | The orchestrator's own tokens (it holds every subagent's final reply) are a new cost line. | Haiku orchestrator; subagents reply with one line; measured as the `orchestrator` row |
| R3 | The read-only Bash allow list is stricter than the old classifier, so agents may hit denials they didn't hit before. | Denials go to `pipeline/.last_guard.jsonl` and are counted in the COST file; extend `policy.sh` |
| R4 | The backstop ignores gitignored paths (`target/`, `pipeline/` state). | Acceptable: those aren't walls |
| R5 | The orchestrator commits on FAIL as well (WIP commits), unlike `orchestrate.sh`. | Prototype simplification; the commit message is tagged `[FAIL]` |
| R6 | No resume, `--from` or `--stage` (FR-2/2a) in the session driver. | Out of prototype scope; decide after the cost data |

Hypothesis still to test: cache reuse across stages and no per-process start-up make the session design cheaper. Note that each subagent has its own system prompt, so cache reuse across *different* roles may be small. Only the measured run decides this.
