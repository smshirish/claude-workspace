#!/usr/bin/env bash
# Tests for runlog-hook.sh (wrap decision, deny/allow mirror) and runlog.py (log + excerpt).
# Fixtures in fixtures/ are trimmed real outputs. Runs in a temp copy; touches nothing in the repo.
set -u
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"   # .claude/hooks (code under test)
FA="$(cd "$HERE/../.." && pwd)"
SETTINGS="$FA/.claude/orchestration/settings"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
PASS=0; FAIL=0
ok()  { PASS=$((PASS+1)); }
bad() { FAIL=$((FAIL+1)); echo "FAIL: $*"; }

# ---------- hook ----------
hook() { # $1 command → prints new command, or nothing if not wrapped
  jq -n --arg c "$1" --arg d "$T" '{tool_name:"Bash",tool_input:{command:$c},cwd:$d}' \
    | HOME="$T/home" CLAUDE_PROJECT_DIR="$T/proj" bash "$HERE/runlog-hook.sh" | jq -r '.hookSpecificOutput.updatedInput.command // empty'
}
decision() {
  jq -n --arg c "$1" '{tool_name:"Bash",tool_input:{command:$c}}' \
    | HOME="$T/home" CLAUDE_PROJECT_DIR="$T/proj" bash "$HERE/runlog-hook.sh" | jq -r '.hookSpecificOutput.permissionDecision // empty'
}
mkdir -p "$T/home/.claude" "$T/proj/.claude"
echo '{}' > "$T/proj/.claude/settings.json"
R="$HERE/runlog.py"
wraps() { local out; out=$(hook "$1"); [ "$out" = "$2" ] && ok || bad "wrap '$1' → '$out' (want '$2')"; }
skips() { local out; out=$(hook "$1"); [ -z "$out" ] && ok || bad "should not wrap '$1' → '$out'"; }

wraps "mvn test"                       "$R -- mvn test"
wraps "mvn -q clean verify"            "$R -- mvn -q clean verify"
wraps "git log --oneline -5"           "$R -- git log --oneline -5"
wraps "git diff claude-101"            "$R -- git diff claude-101"
wraps "git show HEAD"                  "$R -- git show HEAD"
wraps "npm ci"                         "$R -- npm ci"
wraps "npm run build"                  "$R -- npm run build"
wraps "npx playwright test login.spec.ts" "$R -- npx playwright test login.spec.ts"
wraps "cd e2e && source ../bin/env.sh && npx playwright test" "cd e2e && source ../bin/env.sh && $R -- npx playwright test"
wraps "cd /x && mvn test -Dtest=FooTest" "cd /x && $R -- mvn test -Dtest=FooTest"
skips "git status"
skips "git commit -m x"
skips "mvn spring-boot:run"
skips "mvn dependency:tree"
skips "mvn test | grep ERROR"
skips "mvn test > out.txt"
skips "mvn test; echo done"
skips "mvn test &"
skips "ls && mvn test"
skips "mvn test || true"
skips 'echo $(mvn test)'
skips "npm run start"
skips $'mvn test\necho x'

# deny mirror: pipeline stage settings (no decision returned)
pipe() { jq -n --arg c "$2" '{tool_name:"Bash",tool_input:{command:$c}}' | RUNLOG_SETTINGS="$1" bash "$HERE/runlog-hook.sh"; }
denied() { local out; out=$(pipe "$SETTINGS/$1.settings.json" "$2"); [ -z "$out" ] && ok || bad "$1 denies '$2' but it was wrapped"; }
denied spec-agent "mvn test"
denied spec-agent "cd e2e && npx playwright test"
denied reviewer-agent "npx playwright test"
denied reviewer-agent "cd e2e && source ../bin/env.sh && npx playwright test"
out=$(pipe "$SETTINGS/dev-agent.settings.json" "mvn test")
[ -n "$out" ] && [ "$(jq -r '.hookSpecificOutput.permissionDecision // "none"' <<<"$out")" = none ] && ok || bad "pipeline wrap must carry no decision: $out"

# allow mirror: interactive
echo '{"permissions":{"allow":["Bash(mvn test:*)","Bash(source ../bin/env.sh)"],"deny":["Bash(git diff main*)"]}}' > "$T/proj/.claude/settings.json"
[ "$(decision "mvn test -q")" = allow ] && ok || bad "allow mirror: mvn test"
[ -z "$(decision "mvn verify")" ] && ok || bad "allow mirror: mvn verify must not be allowed"
[ "$(decision "cd e2e && mvn test")" = allow ] && ok || bad "allow mirror: cd prefix"
[ -z "$(decision "export X=1 && mvn test")" ] && ok || bad "allow mirror: unallowed prefix segment"
skips "git diff main"
echo '{"permissions":{"allow":["Bash(npm ci)"]}}' > "$T/home/.claude/settings.json"
[ "$(decision "npm ci")" = allow ] && ok || bad "allow mirror: user settings"

# ---------- runner ----------
# Copy the runner into a fake finance-app so logs land in $T.
mkdir -p "$T/fa/.claude/hooks" "$T/bin"
cp "$HERE/runlog.py" "$T/fa/.claude/hooks/"
RUN="$T/fa/.claude/hooks/runlog.py"
X="$HERE/tests/fixtures"
fake() { # $1 name, $2 fixture, $3 rc
  printf '#!/bin/sh\ncat "%s"\nexit %s\n' "$X/$2" "$3" > "$T/bin/$1"; chmod +x "$T/bin/$1"
}
run() { (cd "$T" && PATH="$T/bin:$PATH" python3 "$RUN" -- "$@"); }
has()  { grep -qF -- "$2" <<<"$1" && ok || bad "$3: missing '$2'"; }
size() { local n; n=$(printf '%s' "$1" | wc -c); (( n <= 2000 )) && ok || bad "$2: $n chars > 2000"; }

fake mvn mvn-pass.txt 0
out=$(run mvn test); rc=$?
[ $rc -eq 0 ] && ok || bad "mvn pass rc $rc"
n=$(grep -vc '^log: ' <<<"$out"); (( n <= 5 )) && ok || bad "mvn pass excerpt $n lines"
has "$out" "BUILD SUCCESS" "mvn pass"; has "$out" "Tests run:" "mvn pass"
log=$(sed -n 's/^log: //p' <<<"$out" | head -1)
[[ "$log" == "$T/fa/pipeline/logs/"*-mvn-test.log ]] && ok || bad "interactive log dir: $log"
head -1 "$log" | grep -q '^# cmd: mvn test$' && ok || bad "header cmd"
sed -n 2p "$log" | grep -q "^# cwd: $T$" && ok || bad "header cwd"
sed -n 3p "$log" | grep -q '^# start: ' && ok || bad "header start"
[ "$(tail -1 "$log")" = "# exit: 0" ] && ok || bad "exit line"
[ "$(sed '1,3d;$d' "$log" | wc -l)" -eq "$(wc -l < "$X/mvn-pass.txt")" ] && ok || bad "full output in log"

fake mvn mvn-fail.txt 1
out=$(RUNLOG_WORK_ITEM=24 run mvn test); rc=$?
[ $rc -eq 1 ] && ok || bad "mvn fail rc $rc"
has "$out" "deliberatelyFails" "mvn fail"; has "$out" "BUILD FAILURE" "mvn fail"; size "$out" "mvn fail"
grep -q "^log: $T/fa/pipeline/work-items/24/logs/" <<<"$out" && ok || bad "work-item log dir"

fake mvn mvn-context-fail.txt 1
out=$(run mvn test); size "$out" "mvn context"
has "$out" "MAPPING_FILE" "mvn context (root cause)"; has "$out" "more failures in log" "mvn context (cut)"

fake npx playwright-fail.txt 1
out=$(run npx playwright test); has "$out" "failed" "playwright fail"; size "$out" "playwright fail"
grep -q '^log: .*-playwright-test\.log$' <<<"$out" && ok || bad "playwright log name"
fake npx playwright-pass.txt 0
out=$(run npx playwright test); has "$out" "passed" "playwright pass"
n=$(grep -vc '^log: ' <<<"$out"); (( n <= 5 )) && ok || bad "playwright pass $n lines"

fake npm npm-fail.txt 1
out=$(run npm install x); has "$out" "E404" "npm fail"; size "$out" "npm fail"
fake npm npm-pass.txt 0
out=$(run npm install); has "$out" "up to date" "npm pass"

printf '#!/bin/sh\nseq 1 5000\n' > "$T/bin/git"; chmod +x "$T/bin/git"
out=$(run git log); size "$out" "git long"; has "$out" "lines in log" "git long"

out=$(run no-such-cmd-xyz); rc=$?
[ $rc -eq 127 ] && ok || bad "cannot start rc $rc"

# retention: newest 50 kept
for i in $(seq 1 55); do run git log >/dev/null; done
n=$(ls "$T/fa/pipeline/logs" | wc -l); [ "$n" -eq 50 ] && ok || bad "retention: $n logs"

# signal: SIGTERM reaches the child and the log records it
printf '#!/bin/sh\necho started\nexec sleep 30\n' > "$T/bin/mvn"; chmod +x "$T/bin/mvn"
(cd "$T" && PATH="$T/bin:$PATH" RUNLOG_WORK_ITEM=sig exec python3 "$RUN" -- mvn test) > "$T/sig.out" &
pid=$!; sleep 1; kill -TERM $pid; wait $pid; rc=$?
[ $rc -eq 143 ] && ok || bad "SIGTERM rc $rc"
log=$(sed -n 's/^log: //p' "$T/sig.out")
[ "$(tail -1 "$log")" = "# exit: killed (SIGTERM)" ] && ok || bad "SIGTERM exit line: $(tail -1 "$log")"
pgrep -f "sleep 30" >/dev/null && bad "child still running" || ok

echo "runlog: $PASS passed, $FAIL failed"
[ $FAIL -eq 0 ]
