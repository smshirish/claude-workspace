# Agentic Pipeline (Spec → Requirements review → Design → Design review → Test → Skeleton → Dev → Code review → E2E)

> **Note:** Feature documentation now lives under `docs/work-items/<id>/` (see `docs/document_map.md`). Live documents are `request.md`, `plan.md` and `test-plan.md`. Status and open items are in `pipeline/work-items/<id>/handoff.md`. This document still describes the automated pipeline mechanics; the document layout has moved.

This document describes the **automated** multi-agent pipeline that implements a feature end-to-end with no human in the loop until the final merge decision. It complements [`ai-workflow.md`](./ai-workflow.md), which describes the manual/interactive style of working with Claude Code one class at a time. Use this doc when reviewing, debugging, or changing the automated setup itself.

---

## 1. Why separate OS processes, not sub-agents

The pipeline's safety property is: **the Dev role cannot touch tests, the Test role cannot touch production code, and the Reviewer role cannot touch anything.** This only holds if each role's write scope is enforced by something outside the model's judgment.

In-process sub-agents (the `Agent` tool, `.claude/agents/*.md`) share the parent session's permission grant — a prompt telling a sub-agent "don't touch `src/test`" is a convention, not a control. A misfiring or adversarially-crafted plan could still route a `Write` through the parent's already-approved scope.

Each pipeline role is instead a **fully separate `claude` CLI process**, launched headless (`claude -p`) with its own `--settings <role>.settings.json`. Claude Code's permission system evaluates `permissions.deny` *before* any tool call executes, independent of what the model intended — that check is what makes the scope real. This is also why git's destructive verbs (`commit`, `push`, `merge`) are denied to every role: only the orchestrator process commits, so there is exactly one place in the whole pipeline that touches git history.

---

## 2. Roles

| Role | Settings file | Rule file (prompt/contract) | Can write | Cannot write | Retry behavior |
|---|---|---|---|---|---|
| **Spec Agent** | `orchestration/settings/spec-agent.settings.json` | `rules/spec.md`, `rules/doc-review.md` | `docs/work-items/<id>/request.md`, `plan.md`, `test-plan.md`, `reviews/request-review.md`, `reviews/plan-review.md`, `reviews/test-plan-review.md`; `pipeline/work-items/<id>/handoff.md`, `result.json`; `docs/adrs/` | `src/**`, `e2e/**` | Runs four stages: spec (requirements), requirements_review, design, design_review. Each runs once; a review FAIL escalates to a human |
| **Unit Test Agent** | `orchestration/settings/unit-test-agent.settings.json` | `rules/testing.md` | `src/test/**`; `pipeline/work-items/<id>/missing-types.md` | `src/main/**`, `e2e/**` | Runs once; writes failing tests and lists the production types/members they need but that do not exist in `missing-types.md` (ADR-006) |
| **Dev Agent** | `orchestration/settings/dev-agent.settings.json` | `rules/dev.md` | `src/main/**` | `src/test/**`, `e2e/**` | Skeleton stage (on Haiku, once): compile skeletons for `missing-types.md`. Dev stage: up to 3 attempts against failing tests, then 3 more rounds if the Reviewer requests changes |
| **Reviewer Agent** | `orchestration/settings/reviewer-agent.settings.json` | `rules/reviewer.md` | `docs/work-items/<id>/reviews/code-review.md` only | `src/**`, `e2e/**` | Up to 3 approve/request-changes rounds |
| **E2E Agent** | `orchestration/settings/e2e-agent.settings.json` | `rules/e2e.md` | `e2e/**` | `src/main/**`, `src/test/**` | Runs once; failure halts the pipeline (routed back manually) |

(All paths above are relative to `finance-app/`.)

**Reviews use a different model than the producer.** `REVIEW_MODEL` in `orchestrate.sh` sets the model of each review stage (requirements_review, design_review, reviewer); pre-flight refuses to start if a review would run on the same model as the role that produced the artifact (`PRODUCER_MODEL`). Default: spec, dev on Sonnet; design on Opus (`DESIGN_MODEL`); all reviews on Haiku.

### What each settings file actually does

Every `*.settings.json` follows the same shape:

```json
{
  "permissions": {
    "deny": [ "Edit(<forbidden-path>/**)", "Write(<forbidden-path>/**)", "Bash(git commit*)", "Bash(git push*)", "Bash(git merge*)" ],
    "allow": [ "Bash(mvn test*)", "..." ],
    "defaultMode": "acceptEdits"
  }
}
```

- `defaultMode: acceptEdits` means any `Edit`/`Write` call that **isn't** matched by a `deny` rule is auto-accepted — no interactive prompt, which is required for a headless run. **It does not cover `Bash`.** A headless `claude -p` process has no human to approve a Bash command, so any shell command not matched by an explicit `allow` rule is silently denied — this bit us in the first real pipeline run (Unit Test Agent could write files but every `mvn test` invocation was denied, so it never produced `RESULT.json`). Each role's `allow` list is therefore scoped to exactly the commands its `rules/<role>.md` says it needs (e.g. unit-test-agent: `mvn test*`; e2e-agent: `mvn spring-boot:run*`, `npx playwright*`) — narrowest prefix that covers the role's actual job, not a blanket `Bash(*)`.
- **`.claude/**` is a hardcoded-protected path — no `allow` entry can open it.** After the Bash fix, `mvn test` ran fine but `unit-test-agent` still couldn't produce `RESULT.json`: every `Write` to `.claude/context/RESULT.json`, plus every `Bash`-based workaround (heredoc, `printf`, `python3 -c`), was denied. Isolated testing (running `claude -p` by hand with the exact same settings/flags) proved this has nothing to do with `defaultMode` or `permissions.allow` at all — even an `allow` entry naming the file explicitly didn't help. Any `Write` under `.claude/context/` is blocked by a "sensitive path" policy baked into Claude Code itself, protecting its own config directory from being rewritten by an agent it's supervising. A plain, non-`.claude` directory (e.g. `pipeline/`) is completely unaffected — same settings file, same `acceptEdits` mode, write succeeds immediately. **The fix is architectural, not a settings tweak**: agent-writable coordination output was moved out of `.claude/` entirely (see §3) — `.claude/` stays fully protected, exactly as it should be.
- The `deny` array is the actual guardrail and always wins over `allow`/`defaultMode`. A rule like `Edit(src/test/**)` blocks the Dev Agent from ever modifying test files, regardless of what its prompt says, what the model decides mid-task, or what's in its `allow` list.
- `Bash(git commit*)` / `push*` / `merge*` are denied identically across every role — git history is the orchestrator's exclusive responsibility (see §4).
- **Command output goes to a log (ADR-004).** Each settings file sets `env.BASH_MAX_OUTPUT_LENGTH=2000` and adds a second PreToolUse `Bash` hook, `.claude/hooks/runlog-hook.sh`, after `role-guard.sh`. It rewrites covered commands (`mvn` builds/tests, `git log|diff|show`, `npx playwright test`, `npm install|ci|run build`) to run through `.claude/hooks/runlog.py`, which writes the full output to `pipeline/work-items/<id>/logs/` (newest 50 kept, gitignored) and prints `log: <path>` plus an excerpt. The wrapped command no longer matches the `allow` list; it runs because `role-guard.sh` returns `allow` on the original (verified live, design test 8). `role-guard.sh` strips the runner prefix before checking, and the hook mirrors the stage's `deny` rules (`RUNLOG_SETTINGS`, exported by `orchestrate.sh` with `RUNLOG_WORK_ITEM`) so a denied command is never wrapped. Tests: `.claude/hooks/tests/test-runlog.sh`.
- Reviewer additionally has no path carved out for its own output: `pipeline/REVIEW_<X>.md` is *not* matched by any `deny(src/**|e2e/**)` rule, so it remains writable under `acceptEdits` — this is intentional, not an oversight. "Read-only" means read-only over the codebase, not literally zero bytes written anywhere. Reviewer's `allow` list (`git diff*`, `git log*`, `git show*`) is read-only at the git level too — nothing in it can mutate history.

---

## 3. Coordination contract (how stateless processes hand off work)

Since each role is a fresh process with no memory of the others, everything they need to communicate is a file. Feature documents live in `docs/work-items/<id>/`; agent artifacts (handoff, cost, result, state) live in `pipeline/work-items/<id>/` (layout: `docs/document_map.md`). The rest of `pipeline/` keeps gitignored run debris and `REQUEST_<Feature>.md`. Neither is under `.claude/`, so headless agents can write there directly:

| File | Written by | Read by | Committed to git? |
|---|---|---|---|
| `docs/work-items/<id>/request.md` | orchestrator (copied from `pipeline/REQUEST_<Feature>.md`, written by requirements-agent); the spec stage rewrites it as the spec and the orchestrator appends the raw request as `## Original request` | every downstream role (live document) | Yes |
| `docs/work-items/<id>/plan.md`, `test-plan.md` | Spec Agent in design (updated by design_review) | every downstream role (live documents) | Yes |
| `docs/work-items/<id>/reviews/{request,plan,test-plan}-review.md` | Spec Agent in the review stages | humans | Yes — review records |
| `docs/adrs/NNN-*.md` | Spec Agent in design_review | design and implementation roles | Yes |
| `pipeline/work-items/<id>/handoff.md` | Spec Agent (status, open items); orchestrator appends to `## Pipeline log` | humans, agents | Yes |
| `docs/work-items/<id>/reviews/code-review.md` | Reviewer Agent (one `## Round N` section per round) | orchestrator, Unit Test + Dev Agents on request-changes | Yes — review record |
| `pipeline/work-items/<id>/cost.md` | orchestrator | humans, budget check | Yes |
| `pipeline/work-items/<id>/missing-types.md` | Unit Test Agent (also in test-defect and review rounds) | orchestrator (checks it against the compile errors), Dev Agent in skeleton and dev | Yes — removed by skeleton, or by dev once the tests compile |
| `pipeline/work-items/<id>/result.json` | whichever role just ran | orchestrator only | No (gitignored, overwritten every stage) |
| `pipeline/work-items/<id>/workflow-state.json` | orchestrator | orchestrator (crash/resume visibility) | No (gitignored) |
| `pipeline/.last_<role>.json` | `claude -p --output-format json` | orchestrator, for debugging a failed stage | No (gitignored) |

**`result.json` is the hard contract every role prompt ends with**, e.g.:

```json
{ "stage": "dev", "result": "PASS", "summary": "S-1..S-5, C-1..C-4 all green" }
```

The orchestrator only reads this file to decide pass/fail — never the role's free-text stdout. If a role exits without writing it, the orchestrator treats that as a hard failure (`orchestrate.sh` line: `[[ ! -f "$RESULT_FILE" ]] → exit 1`), because a role that can't confirm its own output can't be trusted to have done it correctly.

**History:** before the work-items layout, PLAN/REVIEW were drafted in `pipeline/` and copied by the orchestrator into the former `.claude/context/` (now `archive/.claude/context/`), because `.claude/**` is write-protected for headless agents (§2). Writing straight to `docs/work-items/<id>/` removes that indirection. The old files are preserved unchanged under `archive/.claude/context/`.

---

## 4. Sequence

```
checkout feature/<id>
  │
  ▼
[Spec Agent]  — skipped if plan.md and test-plan.md already exist in docs/work-items/<id>/
  │  commit: "spec: requirements and design for <Feature> (#<id>)"
  ▼
[Unit Test Agent] — writes tests; lists missing production types in missing-types.md
  │  orchestrator: mvn test-compile errors must be exactly the listed symbols
  │  (tools/ai/missing_types.py); if the tests compile, mvn test must fail
  │  commit: "test: add failing tests for <Feature>"
  ▼
[Skeleton: Dev Agent on Haiku] — optional: runs only if missing-types.md lists types; else unit_test → dev directly
  │  creates the listed types/members, bodies only `throw new UnsupportedOperationException`
  │  orchestrator: only additions under src/main/java; test-compile passes; mvn test still fails
  │  commit: "skeleton: compile skeletons for <Feature>"; missing-types.md removed
  ▼
[Dev Agent] ──(FAIL, attempt < 3)──┐
  │  PASS                          │  feed back failure summary, retry
  │  commit: "feat: implement..."  │
  ▼                                │
[Reviewer Agent] ──(REQUEST_CHANGES, round < 3)──> [Dev Agent] ──┘
  │  APPROVE                            commit: "fix: address review feedback (round N)"
  ▼
[E2E Agent]
  │  commit: "test(e2e): add e2e specs for <Feature>"
  ▼
[Merge] (no agent) status done, commit "docs: pipeline complete for <Feature>",
  │  then tools/ai/merge_branch.sh: push branch, merge --no-ff into claude-101, push claude-101
  ▼
DONE — workflow state "done" only after the merge is pushed
```

- **Dev retry cap: 3 attempts** against failing unit/MockMvc tests. Exceeding it halts the whole run (`exit 2`) rather than looping — a human should look at *why* Dev is stuck rather than let it keep guessing.
- **Reviewer retry cap: 3 rounds** of request-changes ↔ fix. Same reasoning — three rounds of unresolved review comments means the plan or the diff needs a human, not a fourth pass.
- **E2E failure is not auto-retried.** Whether the fix belongs in Dev (prod bug) or the Unit Test Agent (bad fixture/assertion) is a judgment call the orchestrator doesn't make for you; it halts and points at the log.
- **Every stage transition is a commit** on `feature/<id>` (never on `main`), so a bad Dev attempt or a rejected review round is independently bisectable later — nothing is squashed away.
- **No agent ever pushes to `claude-101` or merges.** Agents are denied `git merge`. The orchestrator's final `merge` stage (no agent) runs `tools/ai/merge_branch.sh`, which pushes the branch and merges it into `claude-101` in a temporary worktree, so the caller's checkout is untouched. A conflict or rejected push fails the stage with `claude-101` unchanged; fix it on the branch and re-run, which resumes at `merge` without repeating E2E (#23).
- **The orchestrator pushes once, at start.** It runs `start_publish` after the branch checkout and before the first stage. On a spec start, it first commits the item's `request.md` and `handoff.md`, adding only those two paths. Then it runs `git push -u origin <branch>`. If the push fails, it logs a warning and the run continues. This makes the item visible to `bin/status.sh`, the read-only cross-branch status view, which lists the handoffs each `origin/feature/*` branch changed relative to `origin/claude-101`.

---

## 5. Running it

```bash
cd finance-app
.claude/orchestration/orchestrate.sh Portfolio --item 13   # 13 = GitHub issue → docs/work-items/013-portfolio/
```

- `--item <issue#>` is required. The work-item `<id>` is `<NNN>-<slug>`: the issue number padded to 3 digits, and the slug being `<FeatureName>` in kebab-case (at most 30 characters; a leading issue number is not doubled): `GuiImport --item 20` uses `docs/work-items/020-gui-import/`, `pipeline/work-items/020-gui-import/` and branch `feature/020-gui-import`. An item already started keeps its folder name. The request is read from `docs/work-items/<id>/request.md`, or copied there from `pipeline/REQUEST_<Feature>.md`.
- `full` only, when there is no run state: if `plan.md` and `test-plan.md` exist, the run resumes after design; else if `request.md` has an `## Original request` section, it resumes after spec.
- Prerequisites for the E2E stage are the same as manual E2E runs: nothing else needs to be running beforehand — the E2E Agent starts the backend itself (`mvn spring-boot:run`, per `rules/e2e.md`).
- During the `merge` stage, `workflow-state.json` also names the step in progress in `step` (`status-done`, `commit`, `push-branch`, `update-claude-101`, `merge`, `push-claude-101`); a finished run records the `claude-101` merge commit in `merge_commit`. Set `WORKFLOW_STATE_LOG=<file>` to keep every state written.
- On any halt, `pipeline/work-items/<id>/workflow-state.json` still reflects the last attempted stage, and `pipeline/.last_<role>.json` holds that role's full transcript for debugging.

**Workflows** (ADR-005, `--workflow`, default `full`):

| Workflow | Stages | Spec the agents read |
|---|---|---|
| `full` | spec → requirements_review → design → design_review → unit_test → skeleton → dev → reviewer → e2e → merge | `request.md`, `plan.md`, `test-plan.md` (+ linked ADRs) |
| `fix` | unit_test → skeleton → dev → e2e → merge | `request.md`: its "Acceptance Criteria" list (pre-flight requires at least one `- ` line) |

- `fix` is for small, well-understood changes: no documents are written, and there is no code review. After a manual Dev fix, a `fix` run continues at E2E.
- The workflow is stored in `workflow-state.json` (`workflow`; a state file without it is `full`).

**Testing the orchestrator:** `.claude/orchestration/tests/test-orchestrate.sh` runs `orchestrate.sh` in a scratch clone with a fake `claude` and `mvn` (no tokens, under a minute). It checks both workflows and compares the `full` prompts with `tests/fixtures/prompts-full.txt`; after a deliberate prompt change, refresh that file with `CAPTURE=1` and review its diff. Other zero-cost suites: `.claude/orchestration/tests/test-walls.sh` (role-guard walls and diff backstop), `.claude/hooks/tests/test-runlog.sh` (command-log hook), `tools/ai/tests/test-status-wiring.sh` (backlog/features status and merge step).

**Flags** (see `archive/docs/REQUEST_WorkflowImprovements.md`):

| Command | Effect |
|---|---|
| `orchestrate.sh F --item N` | Resume after the last completed stage (`completed` in the state file). After a Dev escalation, commit your manual fix and re-run: it verifies with `mvn test`, then continues at Reviewer. |
| `orchestrate.sh F --item N --from <stage>` | Start at `<stage>`, continue to the end. |
| `orchestrate.sh F --item N --stage <stage>` | Run only `<stage>` (same prompt, model, settings, cost log, commit), then exit. |
| `orchestrate.sh F --item N --workflow fix` | Run the `fix` workflow (below). A resumed run keeps its stored workflow; a different `--workflow` on an unfinished run exits 3 unless `--force`. |
| `orchestrate.sh F --item N --stage reviewer --no-loop` | One review pass, no test/dev fix rounds. |
| `--force` | Skip the prerequisite check (earlier stages completed) and archive an active foreign state file. |
| `MAX_COST_USD=15 orchestrate.sh F --item N` | Per-feature budget (default 10), summed over `pipeline/work-items/<id>/cost.md`; checked before and after each agent call. |

**Exit codes:** 0 pass · 1 stage failed · 2 escalated (retry cap or budget) · 3 checkpoint/state refused · 4 pre-flight failed · 64 usage.

**Pre-flight** (before any token is spent): `claude`/`jq`/`mvn`/`git` on PATH, git identity set, working tree clean (except this item's `pipeline/work-items/<id>/` and top-level `pipeline/` debris; another item's `pipeline/work-items/` files count as dirty), request file present in `docs/work-items/<id>/` or `pipeline/` when starting at Spec. A finished foreign `workflow-state.json` is archived to `pipeline/archive/`.

**Test defects:** Dev may answer `TEST_DEFECT` instead of working around a test that contradicts the plan; the orchestrator routes the report to the unit-test-agent, commits its fix, and re-runs Dev without consuming a Dev attempt (capped at `MAX_ATTEMPTS` defect rounds).

---

## 6. Reviewing or changing the setup

This section exists so future changes are made in the right file, not by re-deriving the design.

| You want to... | Edit this |
|---|---|
| Change what a role is/isn't allowed to touch | `orchestration/settings/<role>.settings.json` — add/remove `deny` entries for scope, or `allow` entries for new Bash commands the role needs to run. Prefer the narrowest glob that expresses the boundary (`Edit(src/test/**)`, not a bare `Edit`; `Bash(mvn test*)`, not `Bash(mvn *)`). Remember: `deny` always wins over `allow`. |
| Change a role's instructions/behavior | `rules/<role>.md` — this is the actual prompt content each headless invocation is told to follow. |
| Change the retry caps | `MAX_ATTEMPTS` in `orchestration/orchestrate.sh` (currently 3 for both the Dev↔Test loop and the Dev↔Reviewer loop). |
| Change the git strategy (e.g. squash instead of per-stage commits) | `commit_stage()` in `orchestration/orchestrate.sh`. |
| Add a human approval gate mid-pipeline (not just at the end) | Insert an `exit` (or a wait/prompt) between the relevant stages in `orchestrate.sh` — today the only built-in human gate is after E2E passes. |
| Add a new role (e.g. a security-review stage) | 1) new `orchestration/settings/<role>.settings.json` with its own `deny` list, 2) new `rules/<role>.md` contract ending in a `result.json` write instruction, 3) a new stage block in `orchestrate.sh` wired into the sequence. |
| Change the document format all roles read | `docs/work-items/_template/` — `orchestrate.sh` refers to sections by name ("Acceptance Criteria", "Original request", "Related ADRs"), so renaming those headings means updating the prompts in `orchestrate.sh`. |

**Sanity checks after any change:**
```bash
jq empty finance-app/.claude/orchestration/settings/*.json   # settings JSON still valid
bash -n finance-app/.claude/orchestration/orchestrate.sh     # script syntax still valid
```
For behaviour changes, run the script in a throwaway git repo with fake `claude`/`mvn` executables on `PATH` (the fake `claude` writes `pipeline/work-items/<id>/result.json` and prints a usage JSON); this exercises resume, flags, budget and cost-log logic without spending tokens.

---

## 7. Known limitations

- **Cost/latency.** Every stage is a cold process that reloads `CLAUDE.md`, the relevant `rules/*.md`, and the plan file from scratch. A 5-stage feature pays that fixed overhead 5 times (more with retries) — slower wall-clock than one continuous interactive session, traded for the enforcement guarantee in §1.
- **Spec Kit is process-only.** `rules/spec.md` borrows Spec Kit's specify → clarify → plan discipline, but does not use the actual Spec Kit CLI (it requires installing `uv` and produces `spec.md`/`plan.md` in a different shape than the project templates). The Spec Agent's deliverables are `request.md`, `plan.md` and `test-plan.md` from `docs/work-items/_template/`.
- **E2E failure routing is manual.** The orchestrator halts rather than guessing whether an E2E failure is a production bug (→ Dev) or a bad fixture/assertion (→ Unit Test Agent).
- **Automatic merge into `claude-101`.** A fully green pipeline merges without human review of the final diff (see §4; changed from manual merge in #23). Review happens in the Reviewer stage; to keep a human gate, run with `--stage e2e` and merge yourself, or run `--stage merge` when ready.
