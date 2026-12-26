#!/usr/bin/env bash
# Zero-cost test suite for orchestrate.sh (#25, ADR-005): runs the real script in a scratch clone with a
# scratch bare origin, a fake `claude` (scripted results, records every call) and a fake `mvn` on PATH.
# Tests the working-tree versions of .claude/orchestration/, tools/ai/, docs/ and the pipeline templates (uncommitted changes included).
#
# Usage: .claude/orchestration/tests/test-orchestrate.sh            run all cases; exit 0 iff all pass
#        CAPTURE=1 .claude/orchestration/tests/test-orchestrate.sh  rewrite fixtures/prompts-full.txt from the
#            current script's full-workflow prompts. Only after a deliberate prompt change; review the fixture diff.
set -uo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
SRC=$(cd "$HERE/../../.." && pwd)                      # finance-app/ under test
TOP=$(git -C "$SRC" rev-parse --show-toplevel)
APP=${SRC#"$TOP"/}
FIXTURE="$HERE/fixtures/prompts-full.txt"

TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
PASSED=0; FAILED=0
ok()   { PASSED=$((PASSED + 1)); echo "ok   $1"; }
bad()  { FAILED=$((FAILED + 1)); echo "FAIL $1${2:+ — $2}"; }
expect() { local label="$1"; shift; if "$@" >/dev/null 2>&1; then ok "$label"; else bad "$label"; fi; }
expect_eq() { [[ "$2" == "$3" ]] && ok "$1" || bad "$1" "got '$2', want '$3'"; }

# --- Setup ------------------------------------------------------------------------------------
git clone -q "$TOP" "$TMP/repo"
git init -q --bare "$TMP/origin.git"
R="$TMP/repo/$APP"
cd "$R" || exit 1
git remote set-url origin "$TMP/origin.git"
git config user.name test; git config user.email test@example.invalid
git checkout -q -b test-base
rm -rf .claude/orchestration tools/ai
cp -r "$SRC/.claude/orchestration" .claude/orchestration
cp -r "$SRC/tools/ai" tools/ai
rm -rf docs pipeline/work-items/_template; mkdir -p pipeline/work-items
cp -r "$SRC/docs" docs; cp -r "$SRC/pipeline/work-items/_template" pipeline/work-items/_template
B="python3 tools/ai/backlog.py"
$B add --type feature --goal G-T "Test feature 91" --issue 91 >/dev/null
$B add --type process --goal G-T "Test process 92" --issue 92 >/dev/null
$B add --type feature --goal G-T "Test feature 93" --issue 93 >/dev/null
mkdir -p docs/work-items/091-t91 docs/work-items/092-t92
printf '# Request\n\n**Title:** Test feature 91\n\n## Acceptance criteria\n\n- [ ] it works\n\n## Notes\n\n- none\n' > docs/work-items/091-t91/request.md
printf '# Request\n\n**Title:** Test process 92\n\n## Acceptance criteria\n\n## Notes\n\n- no criteria above\n' > docs/work-items/092-t92/request.md
git add -A; git commit -q -m "test setup"
BASE=$(git rev-parse HEAD)

mkdir -p "$TMP/bin"
cat > "$TMP/bin/claude" <<'EOF'
#!/usr/bin/env bash
# Fake claude: stage from the prompt's result contract, result from the first matching $PLAN line.
prompt="" model=""
while (( $# )); do
  case "$1" in -p) prompt="$2"; shift ;; --model) model="$2"; shift ;; esac
  shift
done
stage=$(grep -o '"stage":"[a-z0-9_]*"' <<<"$prompt" | head -1 | cut -d'"' -f4)
[[ -n "$stage" ]] || { echo "fake claude: no \"stage\" contract in prompt" >&2; exit 1; }
jq -nc --arg r "${ROLE_GUARD_ROLE:-}" --arg s "$stage" --arg m "$model" --arg p "$prompt" '{role:$r, stage:$s, model:$m, prompt:$p}' >> "$CALLS"
wi="docs/work-items/$RUNLOG_WORK_ITEM"; pi="pipeline/work-items/$RUNLOG_WORK_ITEM"
case "$stage" in
  # $FAKE_SPEC / $FAKE_REQ_REVIEW: shell command run instead of / after the default write
  spec)                if [[ -n "${FAKE_SPEC:-}" ]]; then bash -c "$FAKE_SPEC"
                       else printf '# Work Item (fake spec)\n\n## 3. Acceptance Criteria\n\n- [ ] it works\n' > "$wi/request.md"; fi ;;
  requirements_review) echo "# Request review (fake)" > "$wi/reviews/request-review.md"
                       [[ -n "${FAKE_REQ_REVIEW:-}" ]] && bash -c "$FAKE_REQ_REVIEW" ;;
  design)              echo "# Plan (fake)" > "$wi/plan.md"; echo "# Test Plan (fake)" > "$wi/test-plan.md" ;;
  design_review)       echo "# Plan review (fake)" > "$wi/reviews/plan-review.md"; echo "# Test plan review (fake)" > "$wi/reviews/test-plan-review.md" ;;
  reviewer)            echo "## Round (fake)" >> "$wi/reviews/code-review.md" ;;
  # $FAKE_MISSING: space-separated missing-types.md sources, one per unit_test call in order ("-" = none)
  unit_test)           read -ra fm <<<"${FAKE_MISSING:-}"; k=$(grep -c '"stage":"unit_test"' "$CALLS"); src=${fm[k-1]:-}
                       [[ -n "$src" && "$src" != - ]] && cp "$src" "$pi/missing-types.md" ;;
  skeleton)            [[ -n "${FAKE_SKELETON:-}" ]] && bash -c "$FAKE_SKELETON" ;;
esac
result=PASS summary=fake
n=$(awk -v s="$stage" '$1 == s {print NR; exit}' "$PLAN")
if [[ -n "$n" ]]; then
  read -r _ result summary <<<"$(sed -n "${n}p" "$PLAN")"
  sed -i "${n}d" "$PLAN"
fi
jq -nc --arg s "$stage" --arg r "$result" --arg m "${summary:-fake}" '{stage:$s, result:$r, summary:$m}' > "$pi/result.json"
echo '{"total_cost_usd":0}'
EOF
cat > "$TMP/bin/mvn" <<'EOF'
#!/usr/bin/env bash
# Fake mvn: result from the first matching $MVN_PLAN line "<goal> <rc> [<log fixture>]" (consumed);
# defaults: test-compile 0, test 1 (new tests fail before dev). The fixture is printed to stdout.
goal=test; for a; do [[ "$a" == test-compile ]] && goal=test-compile; done
echo "$goal" >> "$MVN_CALLS"
rc=0; [[ "$goal" == test ]] && rc=1; fx=""
n=$(awk -v g="$goal" '$1 == g {print NR; exit}' "$MVN_PLAN")
if [[ -n "$n" ]]; then read -r _ rc fx <<<"$(sed -n "${n}p" "$MVN_PLAN")"; sed -i "${n}d" "$MVN_PLAN"; fi
[[ -n "$fx" ]] && cat "$fx"
exit "$rc"
EOF
chmod +x "$TMP/bin/claude" "$TMP/bin/mvn"
export PATH="$TMP/bin:$PATH" CALLS="$TMP/calls" PLAN="$TMP/plan" MVN_CALLS="$TMP/mvn" MVN_PLAN="$TMP/mvnplan"
FX="$SRC/tools/ai/tests/fixtures/missing-types"
ORCH=.claude/orchestration/orchestrate.sh

# --- Helpers ----------------------------------------------------------------------------------
# Fresh scenario: base commit, no feature branches (local or origin), claude-101 = base, no item state.
reset_all() {
  git checkout -q -f test-base; git reset -q --hard "$BASE"; git clean -fdq
  rm -rf pipeline/work-items/09[0-9]-* pipeline/.last_* pipeline/archive pipeline/REQUEST_*
  git for-each-ref --format='%(refname:short)' refs/heads/feature/ | xargs -r git branch -q -D
  git -C "$TMP/origin.git" for-each-ref --format='%(refname)' refs/heads/ | xargs -r -n1 git -C "$TMP/origin.git" update-ref -d
  git branch -q -f claude-101 "$BASE"; git push -q origin claude-101
  : > "$CALLS"; : > "$PLAN"; : > "$MVN_CALLS"; : > "$MVN_PLAN"; unset FAKE_MISSING FAKE_SKELETON FAKE_SPEC FAKE_REQ_REVIEW
}
mvn_plan() { printf '%s\n' "$@" >> "$MVN_PLAN"; }
plan() { printf '%s\n' "$@" >> "$PLAN"; }
E2E_OPT=--e2e   # empty: neither E2E flag given
run() { OUT=$("$ORCH" "$@" $E2E_OPT 2>&1 </dev/null); RC=$?; }
stages() { jq -r .stage "$CALLS" | tr '\n' ' ' | sed 's/ $//'; }
state() { jq -r ".$2" "pipeline/work-items/$1/workflow-state.json" 2>/dev/null; }
origin_head() { git -C "$TMP/origin.git" rev-parse -q --verify "refs/heads/$1" 2>/dev/null; }
# Escalate a run at dev (three failed attempts).
escalate_dev() { plan "dev FAIL a1" "dev FAIL a2" "dev FAIL a3"; run "$@"; }
# Prompts of the recorded calls, with volatile parts replaced by placeholders.
prompts() {
  jq -r '"=== \(.role) \(.stage)\n\(.prompt)"' "$CALLS" \
    | sed -e "s#$R#{ROOT}#g" -e 's/T91/{FEATURE}/g' -e 's#work-items/091-t91#work-items/{ITEM}#g' -e 's/#91/#{ITEM}/g'
}

FULL_ROUND="spec requirements_review design design_review unit_test skeleton dev unit_test dev reviewer unit_test dev reviewer e2e"

# --- Golden prompts (and CAPTURE) -------------------------------------------------------------
# full, fresh: tests declare missing types, dev reports a test defect once, reviewer requests changes once
# -> every prompt kind.
reset_all
export FAKE_MISSING="$FX/valid.md"; mvn_plan "test-compile 1 $FX/valid.log"
plan "dev TEST_DEFECT T.m (T.java:1) — wrong — spec says x" "reviewer FAIL REQUEST_CHANGES"
run T91 --item 91
if [[ -n "${CAPTURE:-}" ]]; then
  [[ $RC == 0 && "$(stages)" == "$FULL_ROUND" ]] || { echo "CAPTURE: full run failed (rc $RC, stages: $(stages)):"; echo "$OUT" | tail -5; exit 1; }
  mkdir -p "$(dirname "$FIXTURE")"; prompts > "$FIXTURE"
  echo "captured $(grep -c '^=== ' "$FIXTURE") prompts into ${FIXTURE#"$SRC"/}"; exit 0
fi

# 1, 20: full workflow, default
expect_eq "1  full: exit 0"                          "$RC" 0
expect_eq "1  full: stage order (defect + review round)" "$(stages)" "$FULL_ROUND"
expect_eq "1  full: state done"                      "$(state 091-t91 status)" done
expect_eq "1  full: state workflow full"             "$(state 091-t91 workflow)" full
expect_eq "1  full: merged into origin claude-101"   "$(git -C "$TMP/origin.git" log -1 --format=%s claude-101)" "Merge feature/091-t91 (#91) into claude-101"
# 2: full prompts unchanged
if [[ -f "$FIXTURE" ]] && diff <(prompts) "$FIXTURE" > "$TMP/prompt.diff"; then ok "2  full: prompts equal fixtures/prompts-full.txt"
else bad "2  full: prompts equal fixtures/prompts-full.txt" "$(head -c 600 "$TMP/prompt.diff" 2>/dev/null)"; fi

# 3, 4, 5: fix workflow, fresh
reset_all
run T91 --item 91 --workflow fix
expect_eq "3  fix: exit 0"                           "$RC" 0
expect_eq "3  fix: stage order"                      "$(stages)" "unit_test dev e2e"
expect_eq "3  fix: state done"                       "$(state 091-t91 status)" done
expect_eq "3  fix: state workflow fix"               "$(state 091-t91 workflow)" fix
expect_eq "3  fix: merged into origin claude-101"    "$(git -C "$TMP/origin.git" log -1 --format=%s claude-101)" "Merge feature/091-t91 (#91) into claude-101"
expect "3  fix: no plan.md or test-plan.md"          test ! -e docs/work-items/091-t91/plan.md -a ! -e docs/work-items/091-t91/test-plan.md
p=$(jq -r .prompt "$CALLS")
expect "4  fix: prompts name request.md"             grep -q 'docs/work-items/091-t91/request.md' <<<"$p"
expect "4  fix: no plan.md/test-plan.md" bash -c '! grep -qE "plan\.md|test-plan\.md" <<<"$1"' _ "$p"
start=$(git log --format=%H --grep='^docs: start T91 (#91)$' feature/091-t91 2>/dev/null)
expect "5  fix: start commit exists"                 test -n "$start"
expect_eq "5  fix: start commit is first on branch"  "$(git rev-parse "$start^" 2>/dev/null)" "$BASE"
expect "5  fix: start commit has backlog in-progress" bash -c 'git show "$1:./docs/project/backlog.md" | grep -q "| in-progress | #91 |"' _ "$start"
expect "5  fix: start commit has handoff"            bash -c 'git show --name-only --format= "$1" | grep -q "pipeline/work-items/091-t91/handoff.md"' _ "$start"
expect "5  fix: handoff names workflow"              grep -q 'work item started on feature/091-t91 (workflow fix)' pipeline/work-items/091-t91/handoff.md
expect "5  fix: branch pushed"                       test -n "$(origin_head feature/091-t91)"

# 6, 7: usage errors
reset_all
run T91 --item 91 --workflow foo
expect_eq "6  unknown workflow: exit 64"             "$RC" 64
expect "6  unknown workflow: lists full fix"         grep -q 'full fix' <<<"$OUT"
expect "6  unknown workflow: no state written"       test ! -e pipeline/work-items/091-t91/workflow-state.json
run T91 --item 91 --workflow fix --stage design
expect_eq "7  fix --stage design: exit 64"           "$RC" 64
expect "7  fix --stage design: lists fix stages"     grep -q 'unit_test skeleton dev e2e merge' <<<"$OUT"

# 8: fix pre-flight on request criteria
reset_all
run T92 --item 92 --workflow fix
expect_eq "8  fix, no criteria: exit 4"              "$RC" 4
expect "8  fix, no criteria: message"                grep -qi 'acceptance criteria' <<<"$OUT"
run T93 --item 93 --workflow fix
expect_eq "8  fix, no request: exit 4"               "$RC" 4
expect_eq "8  no agent called"                       "$(stages)" ""
expect_eq "8  HEAD unchanged"                        "$(git rev-parse HEAD)" "$BASE"
printf '# Request\n\n**Title:** Test process 92\n\n## Acceptance criteria\n\n- [ ] ...\n' > docs/work-items/092-t92/request.md
git commit -q -am "template placeholder only"
run T92 --item 92 --workflow fix
expect_eq "8  fix, template placeholder only: exit 4" "$RC" 4

# 9: fix with pipeline/REQUEST_<F>.md only
reset_all
printf '# Request\n\n**Title:** Test feature 93\n\n## Acceptance criteria\n\n- [ ] works\n' > pipeline/REQUEST_T93.md
run T93 --item 93 --workflow fix --stage unit_test
expect_eq "9  fix from pipeline/REQUEST: exit 0"     "$RC" 0
expect "9  fix from pipeline/REQUEST: request.md committed" git cat-file -e feature/093-t93:./docs/work-items/093-t93/request.md

# 10, 11: resume keeps the stored workflow; a conflicting --workflow is refused
reset_all
escalate_dev T91 --item 91 --workflow fix
expect_eq "10 fix, dev fails 3x: exit 2"             "$RC" 2
run T91 --item 91 --workflow full
expect_eq "11 conflicting --workflow: exit 3"        "$RC" 3
expect "11 conflicting --workflow: names both"       bash -c 'grep -q fix <<<"$1" && grep -q full <<<"$1"' _ "$OUT"
: > "$CALLS"
run T91 --item 91
expect_eq "10 rerun without --workflow: exit 0"      "$RC" 0
expect_eq "10 rerun resumes fix at dev"              "$(stages)" "dev e2e"
expect_eq "10 rerun state workflow fix"              "$(state 091-t91 workflow)" fix
reset_all
escalate_dev T91 --item 91 --workflow fix
plan "dev FAIL b1" "dev FAIL b2" "dev FAIL b3"
run T91 --item 91 --workflow full --force --stage dev
expect_eq "11 --force overrides: runs (exit 2 at dev)" "$RC" 2
expect_eq "11 --force overrides: workflow full"      "$(state 091-t91 workflow)" full

# 12, 13: manual dev fix continues at the stage after dev
reset_all
escalate_dev T91 --item 91 --workflow fix
echo fix > docs/work-items/091-t91/manual-fix.txt; git add -A; git commit -q -m "manual fix"
: > "$CALLS"; mvn_plan "test 0"
run T91 --item 91
expect_eq "12 fix manual dev fix: exit 0"            "$RC" 0
expect "12 fix manual dev fix: mvn verified"         test -s "$MVN_CALLS"
expect_eq "12 fix manual dev fix: continues at e2e"  "$(stages)" "e2e"
reset_all
escalate_dev T91 --item 91
echo fix > docs/work-items/091-t91/manual-fix.txt; git add -A; git commit -q -m "manual fix"
: > "$CALLS"; mvn_plan "test 0"
run T91 --item 91
expect_eq "13 full manual dev fix: continues at reviewer" "$(stages)" "reviewer e2e"

# 14: legacy state file (no workflow field) is read as full
reset_all
git checkout -q -b feature/091-t91
mkdir -p pipeline/work-items/091-t91
jq -n --arg h "$BASE" '{feature:"T91", stage:"reviewer", attempt:1, max_attempts:3, branch:"feature/091-t91", completed:"dev", status:"failed", head:$h, step:"", merge_commit:""}' > pipeline/work-items/091-t91/workflow-state.json
git checkout -q test-base
run T91 --item 91
expect_eq "14 legacy state: exit 0"                  "$RC" 0
expect_eq "14 legacy state: resumes full at reviewer" "$(stages)" "reviewer e2e"
expect_eq "14 legacy state: workflow full"           "$(state 091-t91 workflow)" full

# 15: prerequisite check
reset_all
run T91 --item 91 --from design
expect_eq "15 full --from design, nothing done: exit 3" "$RC" 3

# 16: fix --stage runs one stage
reset_all
run T91 --item 91 --workflow fix --stage unit_test
expect_eq "16 fix --stage unit_test: exit 0"         "$RC" 0
: > "$CALLS"
run T91 --item 91 --stage dev
expect_eq "16 fix --stage dev: exit 0"               "$RC" 0
expect_eq "16 fix --stage dev: only dev"             "$(stages)" "dev"

# 17: document-based resume only in full
reset_all
printf '\n## Original request\n\nraw\n' >> docs/work-items/091-t91/request.md; git add -A; git commit -q -m "requirements"; BASE17=$(git rev-parse HEAD)
run T91 --item 91 --stage requirements_review
expect_eq "17 full, sealed request.md committed: resumes at requirements_review" "$(stages)" "requirements_review"
git checkout -q -f test-base; git reset -q --hard "$BASE17"; git branch -q -D feature/091-t91; rm -rf pipeline/work-items/091-t91; : > "$CALLS"
git push -q origin --delete feature/091-t91 2>/dev/null
run T91 --item 91 --workflow fix --stage unit_test
expect_eq "17 fix, sealed request.md committed: starts at unit_test" "$(stages)" "unit_test"

# 18: test defect in fix
reset_all
plan "dev TEST_DEFECT T.m (T.java:1) — wrong — request says x"
run T91 --item 91 --workflow fix
expect_eq "18 fix test defect: exit 0"               "$RC" 0
expect_eq "18 fix test defect: stages"               "$(stages)" "unit_test dev unit_test dev e2e"
expect "18 fix test defect: defect prompt names request.md" bash -c 'jq -r "select(.stage == \"unit_test\") | .prompt" "$1" | sed -n "/dev agent reports/,\$p" | grep -q "work-items/091-t91/request.md"' _ "$CALLS"

# 19: E2E failure in fix escalates, no merge
reset_all
plan "e2e FAIL 1/2 failed"
run T91 --item 91 --workflow fix
expect_eq "19 fix e2e FAIL: exit 2"                  "$RC" 2
expect_eq "19 fix e2e FAIL: escalated at e2e"        "$(state 091-t91 stage)/$(state 091-t91 status)" e2e/escalated
expect_eq "19 fix e2e FAIL: claude-101 not merged"   "$(origin_head claude-101)" "$BASE"

# 22: rerunning the first stage does not repeat the start
reset_all
run T91 --item 91 --workflow fix --stage unit_test
run T91 --item 91 --stage unit_test
expect_eq "22 rerun first stage: exit 0"             "$RC" 0
expect_eq "22 rerun first stage: one start commit"   "$(git log --format=%s feature/091-t91 | grep -cxF 'docs: start T91 (#91)')" 1
expect_eq "22 rerun first stage: one start line"     "$(grep -c 'work item started' pipeline/work-items/091-t91/handoff.md)" 1

# 21: dirty tree
reset_all
echo x > stray.txt
run T91 --item 91 --workflow fix
expect_eq "21 dirty tree: exit 4"                    "$RC" 4

# 23-26: work-item naming (B-22): new items get <issue#>-<slug>; pre-B-22 items (91, 92) keep <issue#>/ (case 1)
reset_all
printf '# Request\n\n**Title:** Gui import\n\n## Acceptance criteria\n\n- [ ] works\n' > "$TMP/req93.md"; cp "$TMP/req93.md" pipeline/REQUEST_GuiImport.md
run GuiImport --item 93 --workflow fix --stage unit_test
expect_eq "23 new item: exit 0"                      "$RC" 0
expect "23 new item: branch feature/093-gui-import"   git rev-parse -q --verify feature/093-gui-import
expect "23 new item: request in 093-gui-import/"      git cat-file -e feature/093-gui-import:./docs/work-items/093-gui-import/request.md
expect "23 new item: state in 093-gui-import/"        test -f pipeline/work-items/093-gui-import/workflow-state.json
expect "23 new item: prompt names 093-gui-import/"    grep -q 'docs/work-items/093-gui-import' "$CALLS"
expect_eq "23 new item: no old-style folder"         "$(ls -d docs/work-items/93 pipeline/work-items/93 2>/dev/null)" ""
git checkout -q -f test-base
run OtherName --item 93 --workflow fix --stage unit_test
expect_eq "24 other name, same item: refused (exit 3)" "$RC" 3
expect "24 other name, same item: finds 093-gui-import" grep -q 'work-items/093-gui-import/workflow-state.json belongs to' <<<"$OUT"
expect_eq "24 other name, same item: one branch" "$(git for-each-ref --format='%(refname:short)' 'refs/heads/feature/093-*')" feature/093-gui-import

reset_all
cp "$TMP/req93.md" pipeline/REQUEST_93-gui-import.md
run 93-gui-import --item 93 --workflow fix --stage unit_test
expect_eq "25 issue# prefix not doubled"             "$(git for-each-ref --format='%(refname:short)' 'refs/heads/feature/093*')" feature/093-gui-import

reset_all
run AVeryLongFeatureNameThatGoesOnAndOn --item 93 --workflow fix
expect_eq "26 slug over 30 chars: exit 64"           "$RC" 64

# 27-38: skeleton stage (#26, ADR-006)
BA=src/main/java/com/finance/app/domain/model/BankAccount.java
NEWF=src/main/java/com/finance/app/domain/model/FxQuote.java
commits() { git log --reverse --format=%s "$BASE..feature/091-t91" | sed 's/ .*//' | tr '\n' ' ' | sed 's/ $//'; }
# A unit_test run that declares valid.md, explained by valid.log
declare_valid() { export FAKE_MISSING="$FX/valid.md"; mvn_plan "test-compile 1 $FX/valid.log"; }

reset_all
run T91 --item 91 --workflow fix
expect_eq "28 not needed: exit 0"                    "$RC" 0
expect_eq "28 not needed: no skeleton agent call"    "$(stages)" "unit_test dev e2e"
expect_eq "28 not needed: no skeleton commit"        "$(commits | grep -o "skeleton:")" ""
expect "28 not needed: logged"                       grep -q 'skeleton not needed' <<<"$OUT"
reset_all
run T91 --item 91 --workflow fix --stage unit_test
run T91 --item 91 --stage skeleton
expect_eq "28 --stage skeleton, not needed: exit 0, no call" "$RC/$(stages)" "0/unit_test"
expect "28 --stage skeleton, not needed: dev not run" bash -c '! jq -e "select(.stage == \"dev\")" "$1"' _ "$CALLS"

reset_all
declare_valid; export FAKE_SKELETON="printf 'package com.finance.app.domain.model;\npublic record FxQuote(String currency, int rate) {}\n' > $NEWF"
run T91 --item 91
expect_eq "29 skeleton: exit 0"                      "$RC" 0
expect_eq "27 full: stage order"                     "$(stages)" "spec requirements_review design design_review unit_test skeleton dev reviewer e2e"
expect_eq "29 skeleton: Haiku"                       "$(jq -r 'select(.stage == "skeleton") | .model' "$CALLS")" claude-haiku-4-5-20251001
expect_eq "29 skeleton: dev keeps Sonnet"            "$(jq -r 'select(.stage == "dev") | .model' "$CALLS")" claude-sonnet-5-5
expect "27 skeleton commit between test and dev"     grep -q 'test: skeleton: feat' <<<"$(commits)"
expect "29 skeleton: commit"                         bash -c 'git log --format=%s feature/091-t91 | grep -qx "skeleton: compile skeletons for T91"'
expect "29 skeleton: file committed"                 git cat-file -e "feature/091-t91:./$NEWF"
expect "29 skeleton: missing-types.md gone at HEAD"  bash -c '! git cat-file -e feature/091-t91:./pipeline/work-items/091-t91/missing-types.md'
expect "29 skeleton: dev prompt has no missing note" bash -c '! jq -r "select(.stage == \"dev\") | .prompt" "$1" | grep -q "missing-types.md: create them"' _ "$CALLS"

reset_all
mvn_plan "test 0"
run T91 --item 91 --workflow fix
expect_eq "30 tests pass after unit_test: exit 1"    "$RC" 1
expect "30 tests pass after unit_test: message"      grep -q 'must fail before dev' <<<"$OUT"

reset_all
mvn_plan "test-compile 1 $FX/valid.log"
run T91 --item 91 --workflow fix
expect_eq "31 no compile, no list: exit 1"           "$RC" 1
expect_eq "31 no compile, no list: no dev"           "$(stages)" "unit_test"

reset_all
export FAKE_MISSING="$FX/valid.md"; mvn_plan "test-compile 1 $FX/mixed.log"
run T91 --item 91 --workflow fix
expect_eq "32 unlisted error: exit 1"                "$RC" 1
expect "32 unlisted error: names file:line"          grep -q 'ProbeTest.java:9: incompatible types' <<<"$OUT"

reset_all
declare_valid; export FAKE_SKELETON="sed -i 's/^package /package  /' $BA"
run T91 --item 91 --workflow fix
expect_eq "33 changed line: exit 1"                  "$RC" 1
expect "33 changed line: message"                    grep -q "changed or deleted lines: $BA" <<<"$OUT"

# B-36: a record header that only gains components is allowed; changing one is not.
AI=src/main/java/com/finance/app/domain/model/AccountId.java
reset_all
declare_valid; export FAKE_SKELETON="sed -i 's/^public record AccountId(UUID value)/public record AccountId(UUID value, String label)/' $AI"
run T91 --item 91 --workflow fix
expect "33a record widened: no rejection"            bash -c "! grep -q 'changed or deleted lines' <<<\"\$0\"" "$OUT"
expect "33a record widened: header changed"          grep -q 'UUID value, String label' "$AI"

reset_all
declare_valid; export FAKE_SKELETON="sed -i 's/^public record AccountId(UUID value)/public record AccountId(String value)/' $AI"
run T91 --item 91 --workflow fix
expect_eq "33b record component changed: exit 1"     "$RC" 1
expect "33b record component changed: message"       grep -q "changed or deleted lines: $AI" <<<"$OUT"

reset_all
declare_valid; export FAKE_SKELETON="echo x > src/main/resources/x.txt"
run T91 --item 91 --workflow fix
expect_eq "34 non-java file: exit 1"                 "$RC" 1
expect "34 non-java file: names path"                grep -q 'src/main/resources/x.txt' <<<"$OUT"

reset_all
declare_valid; mvn_plan "test-compile 1"
run T91 --item 91 --workflow fix
expect_eq "35 skeleton does not compile: exit 1"     "$RC" 1
expect "35 skeleton does not compile: message"       grep -q 'skeleton: mvn test-compile fails' <<<"$OUT"
reset_all
declare_valid; mvn_plan "test 0"
run T91 --item 91 --workflow fix
expect_eq "35 skeleton tests pass: exit 1"           "$RC" 1
expect "35 skeleton tests pass: message"             grep -q 'skeletons must not implement behaviour' <<<"$OUT"

reset_all
git checkout -q -b feature/091-t91
mkdir -p pipeline/work-items/091-t91
jq -n --arg h "$BASE" '{feature:"T91", workflow:"fix", stage:"dev", attempt:1, max_attempts:3, branch:"feature/091-t91", completed:"unit_test", status:"failed", head:$h, step:"", merge_commit:""}' > pipeline/work-items/091-t91/workflow-state.json
git checkout -q test-base
run T91 --item 91
expect_eq "36 resume after unit_test: exit 0"        "$RC" 0
expect_eq "36 resume after unit_test: skeleton skipped, then dev" "$(stages)" "dev e2e"
reset_all
declare_valid
run T91 --item 91 --workflow fix --stage unit_test
run T91 --item 91 --stage dev
expect_eq "36 --stage dev with missing types listed: exit 3" "$RC" 3
expect "36 --stage dev with missing types listed: names skeleton" grep -q "needs 'skeleton'" <<<"$OUT"

reset_all
export FAKE_MISSING="- $FX/valid.md"; plan "dev TEST_DEFECT T.m (T.java:1) — wrong — request says x"
run T91 --item 91 --workflow fix
expect_eq "37 defect round, bad list: exit 1"        "$RC" 1
expect_eq "37 defect round, bad list: no second dev" "$(stages)" "unit_test dev unit_test"
expect "37 defect round, bad list: label"            grep -q 'test-defect round 1' <<<"$OUT"

reset_all
export FAKE_MISSING="- $FX/valid.md"; plan "dev TEST_DEFECT T.m (T.java:1) — wrong — request says x"
mvn_plan "test-compile 0" "test-compile 1 $FX/valid.log"
run T91 --item 91 --workflow fix
expect_eq "38 defect round, valid list: exit 0"      "$RC" 0
expect "38 defect round, valid list: next dev prompt names it" bash -c 'jq -rs "map(select(.stage == \"dev\")) | last | .prompt" "$1" | grep -q "missing-types.md: create them"' _ "$CALLS"
expect "38 defect round, valid list: removed after dev" bash -c '! git cat-file -e feature/091-t91:./pipeline/work-items/091-t91/missing-types.md'

# 44: E2E runs only when asked for
reset_all
E2E_OPT= run T91 --item 91 --workflow fix
expect_eq "44 no flag: stops before e2e, exit 3"     "$RC" 3
expect_eq "44 no flag: no e2e agent"                 "$(stages)" "unit_test dev"
expect_eq "44 no flag: claude-101 not merged"        "$(origin_head claude-101)" "$BASE"
expect "44 no flag: names both flags"                grep -q -- '--e2e.*--skip-e2e' <<<"$OUT"
E2E_OPT= run T91 --item 91 --skip-e2e
expect_eq "44 then --skip-e2e: exit 0"               "$RC" 0
expect_eq "44 then --skip-e2e: no e2e agent"         "$(stages)" "unit_test dev"
expect "44 then --skip-e2e: merged"                  test "$(origin_head claude-101)" != "$BASE"
expect "44 then --skip-e2e: noted in handoff"        bash -c 'git show feature/091-t91:./pipeline/work-items/091-t91/handoff.md | grep -q "e2e skipped"'
reset_all
E2E_OPT= run T91 --item 91 --workflow fix --e2e --skip-e2e
expect_eq "44 both flags: usage error"               "$RC" 64

# 39: review round lists missing types (FR-6)
reset_all
export FAKE_MISSING="- $FX/valid.md"; plan "reviewer FAIL REQUEST_CHANGES"
run T91 --item 91
expect_eq "39 review round, bad list: exit 1"        "$RC" 1
expect "39 review round, bad list: label"            grep -q 'review round 1' <<<"$OUT"
expect_eq "39 review round, bad list: no dev turn"   "$(jq -rs 'map(.stage) | last' "$CALLS")" unit_test
reset_all
export FAKE_MISSING="$FX/valid.md"; plan "reviewer FAIL REQUEST_CHANGES"
mvn_plan "test-compile 1 $FX/valid.log" "test-compile 1"
run T91 --item 91 --stage reviewer --force
expect_eq "39 review round, valid list: exit 0"      "$RC" 0
expect "39 review round, valid list: dev turn names it" bash -c 'jq -rs "map(select(.stage == \"dev\")) | last | .prompt" "$1" | grep -q "missing-types.md: create them"' _ "$CALLS"
expect "39 review round, dev leaves it uncompiled: list kept" git cat-file -e feature/091-t91:./pipeline/work-items/091-t91/missing-types.md

# 40-43: the orchestrator keeps the raw request as the last section of request.md
RD=docs/work-items/091-t91/request.md
orig() { awk 'f{print} /^## Original request/{f=1}' "$RD"; }
reset_all
run T91 --item 91 --stage spec
expect_eq "40 spec: exit 0"                          "$RC" 0
expect "40 spec: rewritten as the spec"              grep -q 'fake spec' "$RD"
expect "40 spec: raw request kept, headings demoted" bash -c 'grep -q "^\*\*Title:\*\* Test feature 91" <<<"$1" && grep -q "^#### Notes" <<<"$1"' _ "$(orig)"
O1=$(orig); plan "requirements_review PASS"
export FAKE_REQ_REVIEW="sed -i 's/raw/x/; s/Test feature 91/CHANGED/' $RD"
run T91 --item 91 --stage requirements_review
expect_eq "41 review edits the original: exit 0"     "$RC" 0
expect_eq "41 review edits the original: restored"   "$(orig)" "$O1"
expect_eq "41 one Original request section"          "$(grep -c '^## Original request' "$RD")" 1
reset_all
run T91 --item 91 --stage spec
export FAKE_REQ_REVIEW="sed -i '/^## Original request/,\$d' $RD"
run T91 --item 91 --stage requirements_review
expect "42 review removes the original: fails"       test "$RC" -ne 0
expect "42 review removes the original: message"     grep -q 'removed the "Original request" section' <<<"$OUT"
reset_all
export FAKE_SPEC=true
run T91 --item 91 --stage spec
expect "43 spec not rewritten: fails"                test "$RC" -ne 0
expect "43 spec not rewritten: message"              grep -q 'did not rewrite' <<<"$OUT"
expect "43 spec not rewritten: not sealed"           bash -c '! grep -q "^## Original request" "$1"' _ "$RD"

echo
if (( FAILED )); then echo "FAIL: $FAILED of $((PASSED + FAILED))"; exit 1; fi
echo "PASS: $PASSED"
