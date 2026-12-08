#!/usr/bin/env bash
# PreToolUse hook (Bash): run covered noisy commands through runlog.py, which logs the full output and
# prints the log path + an excerpt. See docs/adr/0004-command-output-log-and-excerpt.md.
# Any problem → no output, exit 0: the original command runs unchanged.
# Env: RUNLOG_SETTINGS = the pipeline stage's settings file (deny rules; no allow decision in the pipeline).
set -f
trap 'exit 0' ERR
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RUNLOG="$HERE/runlog.py"

IN="$(cat)"
[[ "$(jq -r '.tool_name // ""' <<<"$IN")" == Bash ]] || exit 0
CMD=$(jq -r '.tool_input.command // ""' <<<"$IN")

# Only simple commands: no pipes, redirects, lists, substitutions, background jobs or newlines.
[[ "$CMD" == *$'\n'* || "$CMD" =~ [\|\;\<\>\`] || "$CMD" == *'$('* ]] && exit 0
[[ "${CMD//&&/}" == *'&'* ]] && exit 0

# Setup prefix (cd / source / . / export segments joined by &&), then the body.
trim() { local s="$1"; s="${s#"${s%%[![:space:]]*}"}"; printf '%s' "${s%"${s##*[![:space:]]}"}"; }
SEGS=()
rest="$CMD"
while [[ "$rest" == *'&&'* ]]; do SEGS+=("$(trim "${rest%%&&*}")"); rest="${rest#*&&}"; done
BODY=$(trim "$rest")
PREFIX=""
for s in "${SEGS[@]}"; do
  [[ "$s" =~ ^(cd|source|\.|export)\  ]] || exit 0
  PREFIX+="$s && "
done

covered() {
  local b="$1"
  case "$b" in
    *spring-boot:run*) return 1 ;;
    "mvn "*) [[ " $b " =~ \ (compile|test|verify|package|install)\  ]] ;;
    "git log"|"git log "*|"git diff"|"git diff "*|"git show"|"git show "*) return 0 ;;
    "npx playwright test"|"npx playwright test "*) return 0 ;;
    "npm install"|"npm install "*|"npm i"|"npm i "*|"npm ci"|"npm ci "*|"npm run build"|"npm run build "*) return 0 ;;
    *) return 1 ;;
  esac
}
covered "$BODY" || exit 0

# Permission rules are checked against the command this hook returns, so mirror them on the original.
if [ -n "${RUNLOG_SETTINGS:-}" ]; then FILES=("$RUNLOG_SETTINGS")
else
  P="${CLAUDE_PROJECT_DIR:-$(jq -r '.cwd // ""' <<<"$IN")}"
  FILES=("$P/.claude/settings.json" "$P/.claude/settings.local.json" "$HOME/.claude/settings.json")
fi
rules() { # $1 deny|allow → one glob per line
  local f
  for f in "${FILES[@]}"; do
    [ -f "$f" ] && jq -r --arg k "$1" '.permissions[$k][]? | select(startswith("Bash(") and endswith(")")) | .[5:-1]' "$f"
  done | sed -E 's/:\*$/*/'
}
matches() { # $1 segment, $2 rule list
  local r
  while IFS= read -r r; do [ -n "$r" ] && [[ "$1" == $r ]] && return 0; done <<<"$2"
  return 1
}
DENY=$(rules deny)
for s in "${SEGS[@]}" "$BODY"; do matches "$s" "$DENY" && exit 0; done

DECISION=""
if [ -z "${RUNLOG_SETTINGS:-}" ]; then
  ALLOW=$(rules allow)
  ok=1
  matches "$BODY" "$ALLOW" || ok=0
  for s in "${SEGS[@]}"; do [[ "$s" == "cd "* ]] || matches "$s" "$ALLOW" || ok=0; done
  (( ok )) && DECISION=allow
fi

NEW="${PREFIX}$(printf '%q' "$RUNLOG") -- $BODY"
jq -c --arg c "$NEW" --arg d "$DECISION" '
  {hookSpecificOutput: ({hookEventName: "PreToolUse", updatedInput: (.tool_input + {command: $c})}
    + (if $d == "" then {} else {permissionDecision: $d, permissionDecisionReason: "allowed by rule (runlog wrap)"} end))}' <<<"$IN"
