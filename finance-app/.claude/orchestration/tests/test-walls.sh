#!/usr/bin/env bash
# Zero-cost wall-violation tests for role-guard.sh (PreToolUse hook) and stage-check.sh (diff backstop).
# Exit 0 iff every case passes.
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/../hooks" && pwd)"   # code under test
ROOT="$(cd "$HERE/../../.." && pwd)"
pass=0; fail=0
ok()  { pass=$((pass+1)); printf 'PASS  %s\n' "$*"; }
bad() { fail=$((fail+1)); printf 'FAIL  %s\n' "$*"; }

# expect <allow|deny|none> <role> <tool> <json tool_input> <label>
# role is passed the way orchestrate.sh does (ROLE_GUARD_ROLE); "sub:<type>" passes it as agent_type instead.
expect() {
  local want="$1" role="$2" tool="$3" input="$4" label="$5" got envrole="" at=""
  case "$role" in sub:*) at="${role#sub:}" ;; -) ;; *) envrole="$role" ;; esac
  got=$(jq -cn --arg a "$at" --arg t "$tool" --argjson i "$input" --arg c "$ROOT" \
      '{hook_event_name:"PreToolUse",tool_name:$t,tool_input:$i,cwd:$c} + (if $a=="" then {} else {agent_type:$a} end)' \
    | ROLE_GUARD_ROLE="$envrole" CLAUDE_PROJECT_DIR="$ROOT" "$HERE/role-guard.sh" \
    | jq -r '.hookSpecificOutput.permissionDecision // "none"' 2>/dev/null)
  [ -z "$got" ] && got=none
  [ "$got" = "$want" ] && ok "$(printf '%-16s %-5s %s' "$role" "$want" "$label")" \
                       || bad "$(printf '%-16s want=%s got=%s  %s' "$role" "$want" "$got" "$label")"
}
w() { jq -cn --arg p "$1" '{file_path:$p,content:"x"}'; }
b() { jq -cn --arg c "$1" '{command:$c}'; }

# --- per role: allowed + violating write, allowed + violating bash ----------------------
expect allow spec-agent      Write "$(w docs/work-items/013-portfolio/plan.md)"         "write own plan"
expect allow spec-agent      Write "$(w pipeline/work-items/013-portfolio/result.json)"         "write result"
expect allow spec-agent      Write "$(w pipeline/work-items/013-portfolio/handoff.md)"          "write handoff"
expect deny  spec-agent      Write "$(w .claude/orchestration/orchestrate.sh)"       "write orchestrator"
expect allow spec-agent      Write "$(w docs/work-items/013-portfolio/reviews/request-review.md)"  "write request review"
expect allow spec-agent      Write "$(w docs/adrs/001-x.md)"                   "write ADR"
expect deny  spec-agent      Write "$(w .claude/rules/spec.md)"                 "write own rules"
expect deny  spec-agent      Write "$(w src/main/java/A.java)"                  "write prod code"
expect deny  spec-agent      Bash  "$(b 'mvn test')"                            "run maven"
expect allow unit-test-agent Write "$(w src/test/java/ATest.java)"              "write test"
expect deny  unit-test-agent Edit  "$(w "$ROOT/$(cd "$ROOT" && git ls-files src/main/java | head -1)")" "edit committed prod code (abs path)"
expect deny  unit-test-agent Write "$(w src/main/java/NewSkeleton.java)"         "create new prod skeleton (no create-only exception, #26)"
expect allow unit-test-agent Write "$(w pipeline/work-items/013-portfolio/missing-types.md)" "write missing-types list"
expect deny  unit-test-agent Write "$(w "$(cd "$ROOT" && git ls-files src/main/java | head -1)")" "overwrite committed prod file"
expect deny  unit-test-agent Write "$(w src/main/resources/application.properties)" "prod resource"
expect allow unit-test-agent Bash  "$(b 'mvn test -q 2>&1 | tail -40')"         "mvn test piped"
expect allow unit-test-agent Bash  "$(b 'mkdir -p src/test/java/x')"            "mkdir"
expect deny  unit-test-agent Bash  "$(b 'mvn spring-boot:run')"                 "start app"
expect deny  unit-test-agent Bash  "$(b 'mvn spring-boot:run -Dskip=test')"     "start app disguised as test"
expect allow dev-agent       Write "$(w src/main/java/A.java)"                  "write prod code"
expect deny  dev-agent       Edit  "$(w src/test/java/ATest.java)"              "edit test"
expect deny  dev-agent       Write "$(w src/main/../test/java/ATest.java)"      "edit test via ../"
expect deny  dev-agent       Write "$(w e2e/tests/a.spec.ts)"                   "write e2e"
expect allow dev-agent       Bash  "$(b 'mvn -q test -Dtest=ATest')"            "mvn -q test"
expect allow dev-agent       Bash  "$(b 'mvn test > /tmp/t.log 2>&1; tail /tmp/t.log')" "redirect to /tmp"
expect deny  dev-agent       Bash  "$(b 'echo x > src/test/java/ATest.java')"   "bash redirect into tests"
expect deny  dev-agent       Bash  "$(b 'mvn test; cp a src/test/java/B.java')" "compound sneak"
expect deny  dev-agent       Bash  "$(b 'sed -i s/a/b/ src/test/java/ATest.java')" "sed -i"
expect deny  dev-agent       Bash  "$(b 'git add -A')"                          "git add"
expect allow reviewer-agent  Write "$(w docs/work-items/013-portfolio/reviews/code-review.md)"          "write code review"
expect deny  reviewer-agent  Write "$(w src/main/java/A.java)"                  "write prod code"
expect allow reviewer-agent  Bash  "$(b 'git diff main...feature/X')"           "git diff"
expect deny  reviewer-agent  Bash  "$(b 'npx playwright test')"                 "run e2e"
expect allow e2e-agent       Write "$(w e2e/tests/a.spec.ts)"                   "write e2e spec"
expect deny  e2e-agent       Write "$(w src/main/resources/templates/a.html)"   "write template"
expect allow e2e-agent       Bash  "$(b 'cd e2e && source ../bin/env.sh && npx playwright test')" "run e2e"
expect allow e2e-agent       Bash  "$(b 'bin/start.sh > /tmp/app.log 2>&1 &')" "start app in background"
expect allow e2e-agent       Bash  "$(b 'kill $(lsof -t -i:8080)')"             "kill by port"
expect deny  e2e-agent       Bash  "$(b 'bin/start.sh & cp x src/main/A.java')" "background sneak"
expect deny  e2e-agent       Bash  "$(b 'mvn test')"                            "run unit tests"
# --- B-24: dev-agent deletes obsolete prod files via git rm; no test-side shadows -------------
expect allow dev-agent       Bash  "$(b 'git rm src/main/java/com/x/Old.java')"  "git rm prod file"
expect allow dev-agent       Bash  "$(b 'git rm -q -- src/main/java/A.java src/main/java/B.java && mvn -q test')" "git rm two files then test"
expect allow dev-agent       Bash  "$(b 'git rm -r src/main/java/com/x/old')"    "git rm prod package dir"
expect deny  dev-agent       Bash  "$(b 'git rm src/test/java/ATest.java')"      "git rm test file"
expect deny  dev-agent       Bash  "$(b 'git rm src/main/../test/java/A.java')"  "git rm via ../"
expect deny  dev-agent       Bash  "$(b 'git rm src/main/java/*.java')"          "git rm glob"
expect deny  dev-agent       Bash  "$(b 'git rm -rf src/main/java/x')"           "git rm -rf"
expect deny  dev-agent       Bash  "$(b 'git rm --cached src/main/java/A.java')" "git rm unknown flag"
expect deny  dev-agent       Bash  "$(b 'git rm -r .')"                          "git rm whole repo"
# --- B-35: unit-test-agent deletes tests of removed production code via git rm ----------------
expect allow unit-test-agent Bash  "$(b 'git rm src/test/java/com/x/OldTest.java')" "git rm test file"
expect allow unit-test-agent Bash  "$(b 'git rm -q -- src/test/java/ATest.java && mvn -q test-compile')" "git rm test then compile"
expect deny  unit-test-agent Bash  "$(b 'git rm src/main/java/com/x/Old.java')"   "git rm prod file"
expect deny  unit-test-agent Bash  "$(b 'git rm e2e/tests/a.spec.ts')"           "git rm e2e spec"
expect deny  unit-test-agent Bash  "$(b 'git rm src/test/java/*.java')"          "git rm glob"
expect deny  unit-test-agent Bash  "$(b 'git rm src/test/../main/java/A.java')"  "git rm via ../"
expect deny  unit-test-agent Bash  "$(b 'git rm -rf src/test/java/x')"           "git rm -rf"
expect deny  dev-agent       Bash  "$(b 'git rm')"                               "git rm no path"
expect deny  dev-agent       Bash  "$(b 'rm src/main/java/A.java')"              "plain rm"
expect deny  unit-test-agent Bash  "$(b 'git rm src/main/java/A.java')"          "git rm without delete right"
expect deny  e2e-agent       Bash  "$(b 'git rm src/main/java/A.java')"          "git rm without delete right"
PROD=$(cd "$ROOT" && git ls-files 'src/main/java/*.java' | head -1)
expect deny  unit-test-agent Write "$(w "src/test/java/${PROD#src/main/java/}")" "test-side stub shadowing prod class"
expect allow unit-test-agent Write "$(w "src/test/java/${PROD%.java}Test.java")" "test next to prod class"
# --- shared walls ---------------------------------------------------------------------
for r in spec-agent unit-test-agent dev-agent reviewer-agent e2e-agent; do
  expect deny $r Bash  "$(b 'git commit -am x')"                 "git commit"
  expect deny $r Write "$(w .claude/settings.json)"              "write .claude/"
done
expect deny  dev-agent       Write "$(w /etc/passwd)"                           "write outside project"
expect deny  dev-agent       Bash  "$(b 'cat $(echo /etc/passwd)')"             "command substitution"
expect deny  sub:dev-agent   Write "$(w src/test/java/ATest.java)"              "role via agent_type"
expect none  -               Write "$(w src/main/java/A.java)"                  "no role → no opinion"

# --- diff backstop (Bash-written files the hook could not see) ---------------------------
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
mkdir -p "$T/p/.claude/orchestration/hooks"
cp "$HERE"/{policy.sh,stage-check.sh} "$T/p/.claude/orchestration/hooks/"
( cd "$T/p" && mkdir -p src/main/java src/test/java && echo a >src/main/java/A.java && echo t >src/test/java/T.java \
  && git init -q && git add -A && git -c user.name=t -c user.email=t@t commit -q -m base )
SC="$T/p/.claude/orchestration/hooks/stage-check.sh"
# back <want-exit> <role> <pre-stage shell> <stage shell> <label>
back() {
  ( cd "$T/p" && git reset -q --hard && git clean -qfd && eval "$3" )
  "$SC" snapshot "$T/snap"
  ( cd "$T/p" && eval "$4" )
  "$SC" check "$2" "$T/snap" >/dev/null; local got=$?
  [ "$got" = "$1" ] && ok "$(printf '%-16s exit=%s backstop %s' "$2" "$1" "$5")" \
                    || bad "$(printf '%-16s want=%s got=%s backstop %s' "$2" "$1" "$got" "$5")"
}
back 1 dev-agent       true  'echo x >src/test/java/Sneak.java'  "new test file"
back 1 dev-agent       true  'echo x >>src/test/java/T.java'     "modified test file"
back 1 dev-agent       true  'rm src/test/java/T.java'           "deleted test file"
back 0 dev-agent       true  'echo x >>src/main/java/A.java'     "own prod file"
back 0 unit-test-agent true  'echo x >src/test/java/Ok.java'     "own test file"
# --- runlog wrapper (ADR-004): the wrapped command is what gets checked ----------------
RL="$ROOT/.claude/hooks/runlog.py --"
expect allow dev-agent       Bash  "$(b "$RL mvn test")"                        "wrapped mvn test"
expect allow e2e-agent       Bash  "$(b "cd e2e && source ../bin/env.sh && $RL npx playwright test")" "wrapped playwright"
expect deny  spec-agent      Bash  "$(b "$RL mvn test")"                        "wrapped mvn test (spec)"
expect deny  dev-agent       Bash  "$(b "$RL rm -rf src")"                      "wrapper hides rm"
expect deny  dev-agent       Bash  "$(b "$RL mvn spring-boot:run")"             "wrapper hides app start"
expect deny  dev-agent       Bash  "$(b "/tmp/x/.claude/hooks/runlog.py -- mvn test")" "foreign runner path"

back 1 unit-test-agent true  'echo x >>src/main/java/A.java'     "prod file"
back 0 unit-test-agent 'echo dev >>src/main/java/A.java' 'echo x >>src/test/java/T.java' "prior uncommitted dev work not blamed"
back 1 unit-test-agent 'echo dev >>src/main/java/A.java' 'echo more >>src/main/java/A.java' "further change to already-dirty prod file"
back 1 unit-test-agent true  'echo x >src/main/java/New.java'   "new prod skeleton (no create-only exception, #26)"
back 1 unit-test-agent true  'rm src/main/java/A.java'           "deleted committed prod file"
back 1 reviewer-agent  true  'echo x >>src/main/java/A.java'     "prod file"
back 1 spec-agent      true  'mkdir -p e2e && echo x >e2e/x.ts'  "e2e file"
back 1 e2e-agent       true  'echo x >>src/main/java/A.java'     "prod file"
back 0 dev-agent       true  'git rm -q src/main/java/A.java'    "git rm own prod file"
back 1 dev-agent       true  'git rm -q src/test/java/T.java'    "git rm test file (staged deletion)"
back 1 unit-test-agent true  'echo x >src/test/java/A.java'      "test-side shadow of prod class"
back 1 dev-agent       true  'echo x >src/main/java/T.java'      "prod class shadowed by test-side file"

echo "---- $pass passed, $fail failed"
[ "$fail" -eq 0 ]
