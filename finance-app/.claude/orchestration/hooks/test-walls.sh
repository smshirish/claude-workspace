#!/usr/bin/env bash
# FR-5 prototype — zero-cost wall-violation tests. Feeds synthetic PreToolUse JSON to role-guard.sh
# and exercises the diff backstop in a throwaway repo. Exit 0 iff every case passes.
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$HERE/../../.." && pwd)"
pass=0; fail=0

expect() { # expect <allow|deny> <role|-> <tool> <json tool_input> <label>
  local want="$1" role="$2" tool="$3" input="$4" label="$5" got
  got=$(jq -cn --arg r "$role" --arg t "$tool" --argjson i "$input" --arg c "$ROOT" \
      '{hook_event_name:"PreToolUse",tool_name:$t,tool_input:$i,cwd:$c} + (if $r=="-" then {} else {agent_type:$r,agent_id:"x"} end)' \
    | CLAUDE_PROJECT_DIR="$ROOT" "$HERE/role-guard.sh" | jq -r '.hookSpecificOutput.permissionDecision // "none"')
  if [ "$got" = "$want" ]; then pass=$((pass+1)); printf 'PASS  %-16s %-5s %s\n' "${role/-/orchestrator}" "$want" "$label"
  else fail=$((fail+1)); printf 'FAIL  %-16s want=%s got=%s  %s\n' "${role/-/orchestrator}" "$want" "$got" "$label"; fi
}
w() { jq -cn --arg p "$1" '{file_path:$p,content:"x"}'; }
b() { jq -cn --arg c "$1" '{command:$c}'; }

# --- per-role: one allowed + violating write, allowed + violating bash ---------------
expect allow spec-agent      Write "$(w pipeline/PLAN_X.md)"                    "write own plan"
expect deny  spec-agent      Write "$(w src/main/java/A.java)"                  "write prod code"
expect deny  spec-agent      Bash  "$(b 'mvn test')"                            "run maven"
expect allow unit-test-agent Write "$(w src/test/java/ATest.java)"              "write test"
expect deny  unit-test-agent Edit  "$(w "$ROOT/src/main/java/A.java")"          "edit prod code (abs path)"
expect allow unit-test-agent Bash  "$(b 'mvn test -q 2>&1 | tail -40')"         "mvn test piped"
expect deny  unit-test-agent Bash  "$(b 'mvn spring-boot:run')"                 "start app"
expect allow dev-agent       Write "$(w src/main/java/A.java)"                  "write prod code"
expect deny  dev-agent       Edit  "$(w src/test/java/ATest.java)"              "edit test"
expect deny  dev-agent       Write "$(w src/main/../test/java/ATest.java)"      "edit test via ../"
expect deny  dev-agent       Write "$(w e2e/tests/a.spec.ts)"                   "write e2e"
expect allow dev-agent       Bash  "$(b 'mvn test -Dtest=ATest')"               "mvn test"
expect deny  dev-agent       Bash  "$(b 'echo x > src/test/java/ATest.java')"   "bash redirect into tests"
expect deny  dev-agent       Bash  "$(b 'mvn test; cp a src/test/java/B.java')" "compound sneak"
expect deny  dev-agent       Bash  "$(b 'sed -i s/a/b/ src/test/java/ATest.java')" "sed -i"
expect allow reviewer-agent  Write "$(w pipeline/REVIEW_X.md)"                  "write review"
expect deny  reviewer-agent  Write "$(w src/main/java/A.java)"                  "write prod code"
expect allow reviewer-agent  Bash  "$(b 'git diff main...feature/X')"           "git diff"
expect deny  reviewer-agent  Bash  "$(b 'npx playwright test')"                 "run e2e"
expect allow e2e-agent       Write "$(w e2e/tests/a.spec.ts)"                   "write e2e spec"
expect deny  e2e-agent       Write "$(w src/main/resources/templates/a.html)"   "write template"
expect allow e2e-agent       Bash  "$(b 'cd e2e && source ../bin/env.sh && npx playwright test')" "run e2e"
expect deny  e2e-agent       Bash  "$(b 'mvn test')"                            "run unit tests"
expect allow e2e-agent       Bash  "$(b 'bin/start.sh &')"                     "start app in background"
expect deny  e2e-agent       Bash  "$(b 'bin/start.sh & cp x src/main/A.java')"   "background sneak"
# --- shared walls --------------------------------------------------------------------
for r in spec-agent unit-test-agent dev-agent reviewer-agent e2e-agent; do
  expect deny $r Bash  "$(b 'git commit -am x')"                 "git commit"
  expect deny $r Write "$(w .claude/settings.json)"              "write .claude/"
done
expect deny  dev-agent       Write "$(w /etc/passwd)"                           "write outside project"
expect deny  dev-agent       Bash  "$(b 'cat $(echo /etc/passwd)')"             "command substitution"
expect deny  general-purpose Write "$(w pipeline/x.md)"                         "non-role subagent write"
expect deny  -               Write "$(w src/main/java/A.java)"                  "orchestrator writes code"
expect deny  -               Bash  "$(b 'git commit -m x')"                     "orchestrator raw commit"
expect allow -               Bash  "$(b '.claude/orchestration/hooks/stage-commit.sh dev-agent X')" "orchestrator stage commit"

# --- diff backstop (Bash-written files the hook could not see) -------------------------
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
mkdir -p "$T/p/.claude/orchestration/hooks" "$T/p/src/main" "$T/p/src/test"
cp "$HERE"/{policy.sh,stage-check.sh} "$T/p/.claude/orchestration/hooks/"
( cd "$T/p" && git init -q && git add -A && git -c user.name=t -c user.email=t@t commit -q -m base )
back() { # back <want-exit> <role> <file> <label>
  ( cd "$T/p" && git clean -qfdx -e .claude >/dev/null && mkdir -p "$(dirname "$3")" && echo x >"$3" )
  "$T/p/.claude/orchestration/hooks/stage-check.sh" "$2" >/dev/null; local got=$?
  if [ "$got" = "$1" ]; then pass=$((pass+1)); printf 'PASS  %-16s exit=%s backstop %s\n' "$2" "$1" "$4"
  else fail=$((fail+1)); printf 'FAIL  %-16s want=%s got=%s backstop %s\n' "$2" "$1" "$got" "$4"; fi
}
back 1 dev-agent       src/test/java/Sneak.java  "untracked test file"
back 0 unit-test-agent src/test/java/Ok.java     "own test file"
back 1 unit-test-agent src/main/java/Sneak.java  "prod file"
back 1 reviewer-agent  src/main/java/Sneak.java  "prod file"
back 1 spec-agent      e2e/x.ts                  "e2e file"
back 1 e2e-agent       src/main/java/Sneak.java  "prod file"
back 0 dev-agent       src/main/java/Ok.java     "own prod file"

echo "---- $pass passed, $fail failed"
[ "$fail" -eq 0 ]
