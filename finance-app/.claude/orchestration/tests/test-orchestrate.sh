#!/usr/bin/env bash
# Zero-cost test suite for orchestrate.sh (#25, ADR-0005): runs the real script in a scratch clone with a
# scratch bare origin, a fake `claude` (scripted results, records every call) and a fake `mvn` on PATH.
# Tests the working-tree versions of .claude/orchestration/ and tools/ai/ (uncommitted changes included).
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
B="python3 tools/ai/backlog.py"
$B add --type feature --goal G-T "Test feature 91" --issue 91 >/dev/null
$B add --type process --goal G-T "Test process 92" --issue 92 >/dev/null
$B add --type feature --goal G-T "Test feature 93" --issue 93 >/dev/null
mkdir -p docs/work-items/91 docs/work-items/92
printf '# Request\n\n**Title:** Test feature 91\n\n## Acceptance criteria\n\n- [ ] it works\n\n## Notes\n\n- none\n' > docs/work-items/91/request.md
printf '# Request\n\n**Title:** Test process 92\n\n## Acceptance criteria\n\n## Notes\n\n- no criteria above\n' > docs/work-items/92/request.md
git add -A; git commit -q -m "test setup"
BASE=$(git rev-parse HEAD)

mkdir -p "$TMP/bin"
cat > "$TMP/bin/claude" <<'EOF'
#!/usr/bin/env bash
# Fake claude: stage from the prompt's result contract, result from the first matching $PLAN line.
prompt=""
while (( $# )); do [[ "$1" == -p ]] && { prompt="$2"; shift; }; shift; done
stage=$(grep -o '"stage":"[a-z0-9_]*"' <<<"$prompt" | head -1 | cut -d'"' -f4)
[[ -n "$stage" ]] || { echo "fake claude: no \"stage\" contract in prompt" >&2; exit 1; }
jq -nc --arg r "${ROLE_GUARD_ROLE:-}" --arg s "$stage" --arg p "$prompt" '{role:$r, stage:$s, prompt:$p}' >> "$CALLS"
wi="docs/work-items/$RUNLOG_WORK_ITEM"; pi="pipeline/work-items/$RUNLOG_WORK_ITEM"
case "$stage" in
  spec)                echo "# Requirements (fake)" > "$wi/requirements.md" ;;
  requirements_review) echo "# Requirements review (fake)" > "$wi/requirements-review.md" ;;
  design)              echo "# Design (fake)" > "$wi/design.md" ;;
  design_review)       echo "# Design review (fake)" > "$wi/design-review.md" ;;
  reviewer)            echo "## Round (fake)" >> "$wi/code-review.md" ;;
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
printf '#!/usr/bin/env bash\necho x >> "$MVN_CALLS"; exit "${MVN_RC:-0}"\n' > "$TMP/bin/mvn"
chmod +x "$TMP/bin/claude" "$TMP/bin/mvn"
export PATH="$TMP/bin:$PATH" CALLS="$TMP/calls" PLAN="$TMP/plan" MVN_CALLS="$TMP/mvn"
ORCH=.claude/orchestration/orchestrate.sh

# --- Helpers ----------------------------------------------------------------------------------
# Fresh scenario: base commit, no feature branches (local or origin), claude-101 = base, no item state.
reset_all() {
  git checkout -q -f test-base; git reset -q --hard "$BASE"; git clean -fdq
  rm -rf pipeline/work-items/9[0-9] pipeline/work-items/9[0-9]-* pipeline/.last_* pipeline/archive pipeline/REQUEST_*
  git for-each-ref --format='%(refname:short)' refs/heads/feature/ | xargs -r git branch -q -D
  git -C "$TMP/origin.git" for-each-ref --format='%(refname)' refs/heads/ | xargs -r -n1 git -C "$TMP/origin.git" update-ref -d
  git branch -q -f claude-101 "$BASE"; git push -q origin claude-101
  : > "$CALLS"; : > "$PLAN"; : > "$MVN_CALLS"
}
plan() { printf '%s\n' "$@" >> "$PLAN"; }
run() { OUT=$("$ORCH" "$@" 2>&1); RC=$?; }
stages() { jq -r .stage "$CALLS" | tr '\n' ' ' | sed 's/ $//'; }
state() { jq -r ".$2" "pipeline/work-items/$1/workflow-state.json" 2>/dev/null; }
origin_head() { git -C "$TMP/origin.git" rev-parse -q --verify "refs/heads/$1" 2>/dev/null; }
# Escalate a run at dev (three failed attempts).
escalate_dev() { plan "dev FAIL a1" "dev FAIL a2" "dev FAIL a3"; run "$@"; }
# Prompts of the recorded calls, with volatile parts replaced by placeholders.
prompts() {
  jq -r '"=== \(.role) \(.stage)\n\(.prompt)"' "$CALLS" \
    | sed -e "s#$R#{ROOT}#g" -e 's/T91/{FEATURE}/g' -e 's#work-items/91#work-items/{ITEM}#g' -e 's/#91/#{ITEM}/g'
}

FULL_ROUND="spec requirements_review design design_review unit_test dev unit_test dev reviewer unit_test dev reviewer e2e"

# --- Golden prompts (and CAPTURE) -------------------------------------------------------------
# full, fresh: dev reports a test defect once, reviewer requests changes once -> every prompt kind.
reset_all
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
expect_eq "1  full: state done"                      "$(state 91 status)" done
expect_eq "1  full: state workflow full"             "$(state 91 workflow)" full
expect_eq "1  full: merged into origin claude-101"   "$(git -C "$TMP/origin.git" log -1 --format=%s claude-101)" "Merge feature/T91 (#91) into claude-101"
# 2: full prompts unchanged
if [[ -f "$FIXTURE" ]] && diff <(prompts) "$FIXTURE" > "$TMP/prompt.diff"; then ok "2  full: prompts equal fixtures/prompts-full.txt"
else bad "2  full: prompts equal fixtures/prompts-full.txt" "$(head -c 600 "$TMP/prompt.diff" 2>/dev/null)"; fi

# 3, 4, 5: fix workflow, fresh
reset_all
run T91 --item 91 --workflow fix
expect_eq "3  fix: exit 0"                           "$RC" 0
expect_eq "3  fix: stage order"                      "$(stages)" "unit_test dev e2e"
expect_eq "3  fix: state done"                       "$(state 91 status)" done
expect_eq "3  fix: state workflow fix"               "$(state 91 workflow)" fix
expect_eq "3  fix: merged into origin claude-101"    "$(git -C "$TMP/origin.git" log -1 --format=%s claude-101)" "Merge feature/T91 (#91) into claude-101"
expect "3  fix: no requirements.md or design.md"     test ! -e docs/work-items/91/requirements.md -a ! -e docs/work-items/91/design.md
p=$(jq -r .prompt "$CALLS")
expect "4  fix: prompts name request.md"             grep -q 'docs/work-items/91/request.md' <<<"$p"
expect "4  fix: no requirements.md/design.md/Test approach" bash -c '! grep -qE "requirements\.md|design\.md|Test approach" <<<"$1"' _ "$p"
start=$(git log --format=%H --grep='^docs: start T91 (#91)$' feature/T91 2>/dev/null)
expect "5  fix: start commit exists"                 test -n "$start"
expect_eq "5  fix: start commit is first on branch"  "$(git rev-parse "$start^" 2>/dev/null)" "$BASE"
expect "5  fix: start commit has backlog in-progress" bash -c 'git show "$1:./docs/backlog.md" | grep -q "| in-progress | #91 |"' _ "$start"
expect "5  fix: start commit has handoff"            bash -c 'git show --name-only --format= "$1" | grep -q "pipeline/work-items/91/handoff.md"' _ "$start"
expect "5  fix: handoff names workflow"              grep -q 'work item started on feature/T91 (workflow fix)' pipeline/work-items/91/handoff.md
expect "5  fix: branch pushed"                       test -n "$(origin_head feature/T91)"

# 6, 7: usage errors
reset_all
run T91 --item 91 --workflow foo
expect_eq "6  unknown workflow: exit 64"             "$RC" 64
expect "6  unknown workflow: lists full fix"         grep -q 'full fix' <<<"$OUT"
expect "6  unknown workflow: no state written"       test ! -e pipeline/work-items/91/workflow-state.json
run T91 --item 91 --workflow fix --stage design
expect_eq "7  fix --stage design: exit 64"           "$RC" 64
expect "7  fix --stage design: lists fix stages"     grep -q 'unit_test dev e2e merge' <<<"$OUT"

# 8: fix pre-flight on request criteria
reset_all
run T92 --item 92 --workflow fix
expect_eq "8  fix, no criteria: exit 4"              "$RC" 4
expect "8  fix, no criteria: message"                grep -qi 'acceptance criteria' <<<"$OUT"
run T93 --item 93 --workflow fix
expect_eq "8  fix, no request: exit 4"               "$RC" 4
expect_eq "8  no agent called"                       "$(stages)" ""
expect_eq "8  HEAD unchanged"                        "$(git rev-parse HEAD)" "$BASE"
printf '# Request\n\n**Title:** Test process 92\n\n## Acceptance criteria\n\n- [ ] ...\n' > docs/work-items/92/request.md
git commit -q -am "template placeholder only"
run T92 --item 92 --workflow fix
expect_eq "8  fix, template placeholder only: exit 4" "$RC" 4

# 9: fix with pipeline/REQUEST_<F>.md only
reset_all
printf '# Request\n\n**Title:** Test feature 93\n\n## Acceptance criteria\n\n- [ ] works\n' > pipeline/REQUEST_T93.md
run T93 --item 93 --workflow fix --stage unit_test
expect_eq "9  fix from pipeline/REQUEST: exit 0"     "$RC" 0
expect "9  fix from pipeline/REQUEST: request.md committed" git cat-file -e feature/93-t93:./docs/work-items/93-t93/request.md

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
expect_eq "10 rerun state workflow fix"              "$(state 91 workflow)" fix
reset_all
escalate_dev T91 --item 91 --workflow fix
plan "dev FAIL b1" "dev FAIL b2" "dev FAIL b3"
run T91 --item 91 --workflow full --force --stage dev
expect_eq "11 --force overrides: runs (exit 2 at dev)" "$RC" 2
expect_eq "11 --force overrides: workflow full"      "$(state 91 workflow)" full

# 12, 13: manual dev fix continues at the stage after dev
reset_all
escalate_dev T91 --item 91 --workflow fix
echo fix > docs/work-items/91/manual-fix.txt; git add -A; git commit -q -m "manual fix"
: > "$CALLS"
run T91 --item 91
expect_eq "12 fix manual dev fix: exit 0"            "$RC" 0
expect "12 fix manual dev fix: mvn verified"         test -s "$MVN_CALLS"
expect_eq "12 fix manual dev fix: continues at e2e"  "$(stages)" "e2e"
reset_all
escalate_dev T91 --item 91
echo fix > docs/work-items/91/manual-fix.txt; git add -A; git commit -q -m "manual fix"
: > "$CALLS"
run T91 --item 91
expect_eq "13 full manual dev fix: continues at reviewer" "$(stages)" "reviewer e2e"

# 14: legacy state file (no workflow field) is read as full
reset_all
git checkout -q -b feature/T91
mkdir -p pipeline/work-items/91
jq -n --arg h "$BASE" '{feature:"T91", stage:"reviewer", attempt:1, max_attempts:3, branch:"feature/T91", completed:"dev", status:"failed", head:$h, step:"", merge_commit:""}' > pipeline/work-items/91/workflow-state.json
git checkout -q test-base
run T91 --item 91
expect_eq "14 legacy state: exit 0"                  "$RC" 0
expect_eq "14 legacy state: resumes full at reviewer" "$(stages)" "reviewer e2e"
expect_eq "14 legacy state: workflow full"           "$(state 91 workflow)" full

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
echo "# Requirements" > docs/work-items/91/requirements.md; git add -A; git commit -q -m "requirements"; BASE17=$(git rev-parse HEAD)
run T91 --item 91 --stage requirements_review
expect_eq "17 full, requirements.md committed: resumes at requirements_review" "$(stages)" "requirements_review"
git checkout -q -f test-base; git reset -q --hard "$BASE17"; git branch -q -D feature/T91; rm -rf pipeline/work-items/91; : > "$CALLS"
git push -q origin --delete feature/T91 2>/dev/null
run T91 --item 91 --workflow fix --stage unit_test
expect_eq "17 fix, requirements.md committed: starts at unit_test" "$(stages)" "unit_test"

# 18: test defect in fix
reset_all
plan "dev TEST_DEFECT T.m (T.java:1) — wrong — request says x"
run T91 --item 91 --workflow fix
expect_eq "18 fix test defect: exit 0"               "$RC" 0
expect_eq "18 fix test defect: stages"               "$(stages)" "unit_test dev unit_test dev e2e"
expect "18 fix test defect: defect prompt names request.md" bash -c 'jq -r "select(.stage == \"unit_test\") | .prompt" "$1" | sed -n "/dev agent reports/,\$p" | grep -q "work-items/91/request.md"' _ "$CALLS"

# 19: E2E failure in fix escalates, no merge
reset_all
plan "e2e FAIL 1/2 failed"
run T91 --item 91 --workflow fix
expect_eq "19 fix e2e FAIL: exit 2"                  "$RC" 2
expect_eq "19 fix e2e FAIL: escalated at e2e"        "$(state 91 stage)/$(state 91 status)" e2e/escalated
expect_eq "19 fix e2e FAIL: claude-101 not merged"   "$(origin_head claude-101)" "$BASE"

# 22: rerunning the first stage does not repeat the start
reset_all
run T91 --item 91 --workflow fix --stage unit_test
run T91 --item 91 --stage unit_test
expect_eq "22 rerun first stage: exit 0"             "$RC" 0
expect_eq "22 rerun first stage: one start commit"   "$(git log --format=%s feature/T91 | grep -cxF 'docs: start T91 (#91)')" 1
expect_eq "22 rerun first stage: one start line"     "$(grep -c 'work item started' pipeline/work-items/91/handoff.md)" 1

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
expect "23 new item: branch feature/93-gui-import"   git rev-parse -q --verify feature/93-gui-import
expect "23 new item: request in 93-gui-import/"      git cat-file -e feature/93-gui-import:./docs/work-items/93-gui-import/request.md
expect "23 new item: state in 93-gui-import/"        test -f pipeline/work-items/93-gui-import/workflow-state.json
expect "23 new item: prompt names 93-gui-import/"    grep -q 'docs/work-items/93-gui-import' "$CALLS"
expect_eq "23 new item: no old-style folder"         "$(ls -d docs/work-items/93 pipeline/work-items/93 2>/dev/null)" ""
git checkout -q -f test-base
run OtherName --item 93 --workflow fix --stage unit_test
expect_eq "24 other name, same item: refused (exit 3)" "$RC" 3
expect "24 other name, same item: finds 93-gui-import" grep -q 'work-items/93-gui-import/workflow-state.json belongs to' <<<"$OUT"
expect_eq "24 other name, same item: one branch" "$(git for-each-ref --format='%(refname:short)' 'refs/heads/feature/93-*')" feature/93-gui-import

reset_all
cp "$TMP/req93.md" pipeline/REQUEST_93-gui-import.md
run 93-gui-import --item 93 --workflow fix --stage unit_test
expect_eq "25 issue# prefix not doubled"             "$(git for-each-ref --format='%(refname:short)' 'refs/heads/feature/93*')" feature/93-gui-import

reset_all
run AVeryLongFeatureNameThatGoesOnAndOn --item 93 --workflow fix
expect_eq "26 slug over 30 chars: exit 64"           "$RC" 64

echo
if (( FAILED )); then echo "FAIL: $FAILED of $((PASSED + FAILED))"; exit 1; fi
echo "PASS: $PASSED"
