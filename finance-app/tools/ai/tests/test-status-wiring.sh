#!/usr/bin/env bash
# Zero-cost test of backlog/features status wiring and the merge step (#23): features_status.py,
# merge_branch.sh and orchestrate.sh start/done/merge paths, in a scratch clone with a scratch bare origin and stub claude/mvn on PATH.
# Tests the working-tree versions of the files under test (uncommitted changes included).
# Usage: tools/ai/tests/test-status-wiring.sh   (from finance-app/). Exit 0 iff every check passes.
set -euo pipefail

SRC=$(cd "$(dirname "$0")/../../.." && pwd)               # finance-app/ under test
TOP=$(git -C "$SRC" rev-parse --show-toplevel)
APP=${SRC#"$TOP"/}                                     # finance-app path inside the repo
UNDER_TEST=(.claude/orchestration/orchestrate.sh tools/ai/backlog.py tools/ai/features_status.py tools/ai/merge_branch.sh docs/project/changelog.md docs/project/backlog.md)

TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
N=0
ok()   { N=$((N + 1)); }
fail() { echo "FAIL: $*" >&2; exit 1; }
check() { local label="$1"; shift; "$@" >/dev/null 2>&1 && ok || fail "$label"; }

# --- 1. Setup -----------------------------------------------------------------------------
git clone -q "$TOP" "$TMP/repo"
git init -q --bare "$TMP/origin.git"
R="$TMP/repo/$APP"
cd "$R"
git remote set-url origin "$TMP/origin.git"
git config user.name test; git config user.email test@example.invalid
git checkout -q -b test-base
rm -rf "$R/docs" "$R/pipeline/work-items/_template"; mkdir -p "$R/pipeline/work-items"
cp -r "$SRC/docs" "$R/docs"; cp -r "$SRC/pipeline/work-items/_template" "$R/pipeline/work-items/_template"
for f in "${UNDER_TEST[@]}"; do cp "$SRC/$f" "$R/$f"; done
B="python3 tools/ai/backlog.py"; F="python3 tools/ai/features_status.py"
$B add --type feature --goal G-T "Test feature 99" --issue 99 >/dev/null
$B add --type process --goal G-T "Test process 98" --issue 98 >/dev/null
git add -A; git commit -q -m "test setup"
BASE=$(git rev-parse HEAD)
git branch -f claude-101 "$BASE"; git push -q origin claude-101    # scratch integration branch

clean() { git diff --quiet; }

# --- 2. Script checks (AC 2, 3) -----------------------------------------------------------
# request.md stays untracked here and is removed after; the orchestrator copies it from pipeline/REQUEST_*.
mkdir -p docs/work-items/099-t99
printf '# Request\n\n**Title:** Test feature 99\n' > docs/work-items/099-t99/request.md
$F start 99 >/dev/null
[[ $(git diff -U0 docs/project/changelog.md | grep -c '^+|') == 1 ]] || fail "start 99 adds exactly one row"; ok
grep -qxF '| — | Test feature 99 | | G-T | #99 | work started |' docs/project/changelog.md || fail "start 99 row text"; ok
git commit -qam s1; $F start 99 >/dev/null; check "start 99 idempotent" clean
$F done 99 >/dev/null
[[ $(git diff -U0 docs/project/changelog.md | grep '^+|') == '+| — | Test feature 99 | | G-T | #99 | done |' ]] || fail "done 99 changes only Status"; ok
git commit -qam s2; $F done 99 >/dev/null; check "done 99 idempotent" clean
[[ $($F start 98) == "n/a (process)" ]] || fail "start 98 prints n/a (process)"; ok
check "start 98 no change" clean
if $F start 97 >/dev/null 2>&1; then fail "start 97 must exit non-zero"; fi; ok
check "start 97 no change" clean
git reset -q --hard "$BASE"; rm -rf docs/work-items/099-t99
printf '# Request\n\n**Title:** Test feature 99\n' > pipeline/REQUEST_T99.md

# --- 3. Stub agents -----------------------------------------------------------------------
mkdir -p "$TMP/bin"
cat > "$TMP/bin/claude" <<'EOF'
#!/usr/bin/env bash
echo x >> "${STUB_CALLS:?}"
[[ -n "${STUB_FAIL:-}" ]] || printf '{"stage":"e2e","result":"PASS","summary":"stub"}\n' > pipeline/work-items/099-t99/result.json
echo '{"total_cost_usd":0}'
EOF
printf '#!/usr/bin/env bash\nexit 0\n' > "$TMP/bin/mvn"
chmod +x "$TMP/bin/claude" "$TMP/bin/mvn"
export PATH="$TMP/bin:$PATH" STUB_CALLS="$TMP/calls"; : > "$STUB_CALLS"
ORCH=.claude/orchestration/orchestrate.sh

# --- 4. Pre-flight (AC 4) -----------------------------------------------------------------
set +e; out=$($ORCH T97 --item 97 2>&1); rc=$?; set -e
[[ $rc == 4 ]] || fail "pre-flight exit 4 for #97 (got $rc): $out"; ok
grep -q '#97' <<<"$out" || fail "pre-flight message names #97"; ok
[[ $(git rev-parse HEAD) == "$BASE" ]] || fail "pre-flight commits nothing"; ok
compgen -G "pipeline/.last_*" >/dev/null && fail "pre-flight runs no agent"; ok

# --- 5. Start path (AC 5) -----------------------------------------------------------------
set +e; out=$(STUB_FAIL=1 $ORCH T99 --item 99 --stage spec 2>&1); set -e
START=$(git log --format=%H --grep='^docs: start T99 (#99)$' feature/099-t99 2>/dev/null || true)
[[ -n "$START" ]] || fail "start commit exists: $out"; ok
files=$(git show --name-only --format= "$START")
for f in docs/work-items/099-t99/request.md pipeline/work-items/099-t99/handoff.md docs/project/backlog.md docs/project/changelog.md; do
  grep -qxF "$APP/$f" <<<"$files" || fail "start commit includes $f"; ok
done
git show "$START:./docs/project/backlog.md" | grep -q '| feature | in-progress | #99 |' || fail "backlog in-progress in start commit"; ok
git show "$START:./docs/project/changelog.md" | grep -qxF '| — | Test feature 99 | | G-T | #99 | work started |' || fail "features work started in start commit"; ok
git -C "$TMP/origin.git" rev-parse -q --verify refs/heads/feature/099-t99 >/dev/null || fail "branch pushed to scratch origin"; ok

# --- 6. End path with merge conflict, then resume (AC 6, 8, 9) ------------------------------
git clone -q -b claude-101 "$TMP/origin.git" "$TMP/c2"
C2="$TMP/c2/$APP"
git -C "$C2" config user.name test; git -C "$C2" config user.email test@example.invalid
sed -i 's/| Test feature 99 |/| Test feature 99 (edited) |/' "$C2/docs/project/backlog.md"
git -C "$C2" commit -qam "conflicting edit"; git -C "$C2" push -q origin claude-101
ORIGIN_C=$(git -C "$TMP/origin.git" rev-parse claude-101)
SL="$TMP/state.log"
set +e; out=$(WORKFLOW_STATE_LOG="$SL" $ORCH T99 --item 99 --from e2e --force 2>&1); rc=$?; set -e
[[ $rc == 1 ]] || fail "merge conflict exits 1 (got $rc): $out"; ok
grep -q 'conflicts' <<<"$out" || fail "message names the conflict: $out"; ok
[[ $(git -C "$TMP/origin.git" rev-parse claude-101) == "$ORIGIN_C" ]] || fail "origin claude-101 unchanged on conflict"; ok
[[ $(git branch --show-current) == feature/099-t99 ]] || fail "still on feature/099-t99 after conflict"; ok
[[ $(git worktree list | wc -l) == 1 ]] || fail "no leftover worktree"; ok
[[ $(jq -r '.stage + "/" + .status' pipeline/work-items/099-t99/workflow-state.json) == merge/failed ]] || fail "state failed at merge"; ok
[[ $(jq -r .step pipeline/work-items/099-t99/workflow-state.json) == merge ]] || fail "AC 11: failed state names step merge"; ok

git -C "$C2" revert --no-edit HEAD >/dev/null; git -C "$C2" push -q origin claude-101
calls=$(wc -l < "$STUB_CALLS")
: > "$SL"
out=$(WORKFLOW_STATE_LOG="$SL" $ORCH T99 --item 99 2>&1) || fail "resume at merge: $out"
[[ $(wc -l < "$STUB_CALLS") == "$calls" ]] || fail "resume runs no agent (no E2E repeat)"; ok
grep -q "starting at stage 'merge'" <<<"$out" || fail "plain re-run starts at merge: $out"; ok
[[ $(git branch --show-current) == feature/099-t99 ]] || fail "still on feature/099-t99 after merge"; ok
[[ $(jq -r .status pipeline/work-items/099-t99/workflow-state.json) == done ]] || fail "state done after merge"; ok
[[ -z $(git status --porcelain) ]] || fail "tree clean after merge: $(git status --porcelain)"; ok
O=$(git -C "$TMP/origin.git" rev-parse claude-101)
[[ $(git -C "$TMP/origin.git" log -1 --format=%s "$O") == "Merge feature/099-t99 (#99) into claude-101" ]] || fail "origin claude-101 has merge commit"; ok
[[ $(git -C "$TMP/origin.git" rev-parse "$O^2") == $(git rev-parse feature/099-t99) ]] || fail "merge 2nd parent is branch tip"; ok
[[ $(git -C "$TMP/origin.git" rev-parse feature/099-t99) == $(git rev-parse feature/099-t99) ]] || fail "branch pushed before merge"; ok
git -C "$TMP/origin.git" show "$O:$APP/docs/project/changelog.md" | grep -qxF '| — | Test feature 99 | | G-T | #99 | done |' || fail "merge carries done status"; ok
# AC 11: progress recorded step by step; done state names the merge commit
steps=$(jq -r 'select(.stage == "merge" and .step != "") | .step' "$SL" | uniq | tr '\n' ' ')
[[ $steps == "status-done commit push-branch update-claude-101 merge push-claude-101 " ]] || fail "AC 11: step order: $steps"; ok
[[ $(jq -r '.step + "/" + .merge_commit' pipeline/work-items/099-t99/workflow-state.json) == "/$O" ]] || fail "AC 11: done state has merge_commit, no step"; ok

# AC 10: re-running the merge script is a no-op
out=$(tools/ai/merge_branch.sh feature/099-t99 99 2>&1) || fail "merge script re-run: $out"
grep -q '^already merged' <<<"$out" || fail "re-run reports already merged: $out"; ok
[[ $(git -C "$TMP/origin.git" rev-parse claude-101) == "$O" ]] || fail "re-run creates no commit"; ok

COMPLETE=$(git log --format=%H --grep='^docs: pipeline complete for T99 (#99)$' feature/099-t99 | tail -1)
[[ -n "$COMPLETE" ]] || fail "pipeline complete commit exists"; ok
files=$(git show --name-only --format= "$COMPLETE")
for f in docs/project/backlog.md docs/project/changelog.md; do grep -qxF "$APP/$f" <<<"$files" || fail "complete commit includes $f"; ok; done
awk '/^## Done \/ dropped/{d=1} d && /\| feature \| done \| #99 \|/{f=1} END{exit !f}' docs/project/backlog.md || fail "#99 done in Done table"; ok
grep -qxF '| — | Test feature 99 | | G-T | #99 | done |' docs/project/changelog.md || fail "features done"; ok
grep -q 'backlog B-[0-9]* → in-progress; features: work started' pipeline/work-items/099-t99/handoff.md || fail "handoff start line"; ok
grep -q 'backlog B-[0-9]* → done; features: done' pipeline/work-items/099-t99/handoff.md || fail "handoff done line"; ok

echo "PASS: $N checks"
