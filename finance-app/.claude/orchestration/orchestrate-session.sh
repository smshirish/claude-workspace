#!/usr/bin/env bash
# FR-5 prototype — single-session pipeline. ONE headless `claude -p` session (G3) dispatches the five
# role subagents (fresh context each, G2; own model each, G4). Walls (G1) are enforced by the
# PreToolUse hook hooks/role-guard.sh plus the post-stage diff backstop in hooks/stage-commit.sh.
# Control flow (retries, review loop) lives in the orchestrator prompt — the main risk of this design.
# Usage: orchestrate-session.sh <FeatureName>      env: MAX_COST_USD (10), ORCH_MODEL (haiku)
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
F="${1:?usage: orchestrate-session.sh <FeatureName>}"
O=.claude/orchestration; CTX=.claude/context; P=pipeline
MAX_COST_USD="${MAX_COST_USD:-10}"; ORCH_MODEL="${ORCH_MODEL:-claude-haiku-4-5-20251001}"
BRANCH="feature/$F"; PLAN="$CTX/PLAN_${F}.md"; REVIEW="$CTX/REVIEW_${F}.md"

die() { echo "PREFLIGHT: $*" >&2; exit 1; }
for c in claude jq mvn; do command -v $c >/dev/null || die "$c not on PATH"; done
git config user.name >/dev/null && git config user.email >/dev/null || die "set git user.name/user.email"
[ -z "$(git status --porcelain)" ] || die "working tree not clean"
REQ=""; for r in "$P/REQUEST_${F}.md" "$CTX/REQUEST_${F}.md"; do [ -f "$r" ] && REQ="$r" && break; done
[ -n "$REQ" ] || die "no request file at $P/REQUEST_${F}.md"
mkdir -p "$P"
git rev-parse --verify "$BRANCH" >/dev/null 2>&1 && git checkout -q "$BRANCH" || git checkout -q -b "$BRANCH"
rm -f "$P/RESULT.json"

C="$O/hooks/stage-commit.sh"
PROMPT=$(cat <<EOF
You are the pipeline orchestrator for feature $F. You do NOT write code, tests or docs yourself.
You only (a) launch subagents with the Agent tool, passing the stage prompt below VERBATIM, and
(b) after EVERY subagent returns, run: $C <agent> $F "<short message>"
It prints "RESULT: <PASS|FAIL|TEST_DEFECT|MISSING> — summary". Exit 1 = wall violation: STOP at once.
Never launch two subagents at once. Never retry a stage beyond the limits below. Do not read source files.

STAGES (in order):
1. spec-agent:
   Follow .claude/rules/spec.md. Feature: $F. Requirements are in $REQ — read it.
   Write the plan to $P/PLAN_${F}.md using $CTX/PLAN_template.md as the structure.
   When done, write $P/RESULT.json as {"stage":"spec","result":"PASS","summary":"<one line>"}.
   Not PASS → STOP.
2. unit-test-agent:
   Follow .claude/rules/testing.md. Read $PLAN section 4 (Test Scenarios).
   Write unit/MockMvc tests for feature $F, expected to fail (no production code exists yet).
   Run mvn test and confirm the new tests fail for the expected reason, not a compile error.
   Write $P/RESULT.json as {"stage":"unit_test","result":"PASS|FAIL","summary":"<one line, note test IDs written>"}.
   Not PASS → STOP.
3. dev-agent (max 3 attempts; TEST_DEFECT rounds do not count, max 3 of those):
   Follow .claude/rules/dev.md. Read $PLAN sections 1-3.
   Implement production code so all tests for feature $F pass. Run mvn test to verify.
   Write $P/RESULT.json as {"stage":"dev","result":"PASS|FAIL|TEST_DEFECT","summary":"<one line; for TEST_DEFECT: file:line — reason>"}.
   FAIL → relaunch dev-agent, appending: "Previous attempt failed: <summary>. Fix the specific failing tests, do not restart from scratch."
   TEST_DEFECT → launch unit-test-agent with: "Follow .claude/rules/testing.md. The dev agent reports these tests contradict $PLAN: <summary>. Fix only those tests to match the plan. Write $P/RESULT.json as {\"stage\":\"unit_test\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line>\"}." then relaunch dev-agent appending "The test defect you reported was handled by the test agent. Continue from the current code; do not restart."
   3 failed attempts → STOP (escalate).
4. reviewer-agent (max 3 rounds):
   Follow .claude/rules/reviewer.md. Compare \`git diff main...$BRANCH\` against $PLAN.
   Write your verdict to $P/REVIEW_${F}.md.
   Write $P/RESULT.json as {"stage":"reviewer","result":"PASS|FAIL","summary":"APPROVE or REQUEST_CHANGES, one line"}.
   PASS → stage 5. FAIL (round < 3) → launch unit-test-agent with:
   "Follow .claude/rules/testing.md. Read $REVIEW. For every blocking [CRITICAL]/[HIGH] issue describing a correctness or behavior gap, add or strengthen tests in src/test/java that encode the correct expected behavior. Do not modify src/main/java. mvn test may legitimately fail against the current (buggy) implementation — that is expected. Write $P/RESULT.json as {\"stage\":\"unit_test\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line>\"}."
   then dev-agent with: "Follow .claude/rules/dev.md. Reviewer requested changes, see $REVIEW. Address every point, then run mvn test. Write $P/RESULT.json as {\"stage\":\"dev\",\"result\":\"PASS|FAIL\",\"summary\":\"<one line>\"}."
   then the next reviewer round. FAIL in round 3 → STOP (escalate).
5. e2e-agent:
   Follow .claude/rules/e2e.md. Read $PLAN section 5.
   Start the backend (bin/start.sh, background) if not already running, then write/run Playwright specs for $F (run \`source bin/env.sh\` first so ADMIN_PASSWORD is set).
   Write $P/RESULT.json as {"stage":"e2e","result":"PASS|FAIL","summary":"<one line, e.g. 8/8 passed>"}.

FINAL ANSWER: one line per stage launch, "<n>. <agent> → <RESULT line>", then "PIPELINE: DONE|STOPPED <reason>".
EOF
)

export ROLE_GUARD_LOG="$PWD/$P/.last_guard.jsonl"; : >"$ROLE_GUARD_LOG"
set +e
claude -p "$PROMPT" --model "$ORCH_MODEL" --agents "$(cat $O/agents.json)" \
  --settings "$O/settings/session.settings.json" --permission-mode acceptEdits \
  --max-budget-usd "$MAX_COST_USD" --output-format json > "$P/.last_session.json"
rc=$?; set -e

COST="$CTX/COST_${F}_session.md"
{ echo "# Cost — $F (single-session + hooks prototype, $(date -I))"; echo
  "$O/hooks/session-cost.sh" "$P/.last_session.json" "$PWD"; echo
  echo "Hook denials: $(jq -s 'map(select(.decision=="deny")) | length' "$ROLE_GUARD_LOG")"; } >"$COST"
jq -r '.result // "no result"' "$P/.last_session.json" | tail -20
cat "$COST"
git add "$COST" && git commit -q -m "pipeline($F): session cost log" || true
exit $rc
