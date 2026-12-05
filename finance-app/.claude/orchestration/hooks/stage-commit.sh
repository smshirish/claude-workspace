#!/usr/bin/env bash
# FR-5 prototype — the only commit path in the single-session design. The orchestrator session calls
# it after each subagent stage: diff backstop → promote drafts into .claude/context → commit.
# Usage: stage-commit.sh <role> <Feature> [message]
# Prints "RESULT: <PASS|FAIL|TEST_DEFECT|MISSING> — summary". Exit 0 committed, 1 wall violation
# (nothing committed), 3 no RESULT.json.
set -uo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROLE="${1:?role}"; F="${2:?feature}"; MSG="${3:-$ROLE stage}"
cd "$HERE/../../.." || exit 1
if ! "$HERE/stage-check.sh" "$ROLE"; then
  echo "Backstop rejected $ROLE stage — working tree left as-is for inspection." >&2
  exit 1
fi
case "$ROLE" in   # .claude/ is protected from agents; promotion is done here, as orchestrate.sh does
  spec-agent)     cp "pipeline/PLAN_${F}.md"   ".claude/context/PLAN_${F}.md"   || exit 1 ;;
  reviewer-agent) cp "pipeline/REVIEW_${F}.md" ".claude/context/REVIEW_${F}.md" || exit 1 ;;
esac
# consume the stage result so a stale PASS can never be read by the next stage
R=pipeline/RESULT.json
if [ -f "$R" ]; then
  res=$(jq -r '.result // "MISSING"' "$R"); sum=$(jq -r '.summary // ""' "$R")
  mv "$R" "pipeline/.last_result_${ROLE}_$(date +%s).json"   # gitignored (.last_*.json)
else res=MISSING; sum="agent wrote no RESULT.json"; fi
git add -A && git commit -q -m "pipeline($F): $MSG [$res]" >/dev/null || true
echo "RESULT: $res — $sum"
[ "$res" = MISSING ] && exit 3
exit 0
