#!/usr/bin/env bash
# FR-5 prototype — PreToolUse hook. Enforces per-role write walls and Bash allow lists for
# role subagents in a single orchestrating session. Evaluated by the harness, not the model.
# stdin: hook JSON (agent_type present only for subagent calls). Always emits an explicit decision
# for Bash/Write/Edit/NotebookEdit so behaviour never depends on the session's permission mode.
set -uo pipefail
set -f   # globs in policy are patterns, never filename expansions
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$HERE/policy.sh"

IN="$(cat)"
TOOL=$(jq -r '.tool_name // ""' <<<"$IN")
ROLE=$(jq -r '.agent_type // ""' <<<"$IN")
ROOT="${CLAUDE_PROJECT_DIR:-$(jq -r '.cwd // ""' <<<"$IN")}"
LOG="${ROLE_GUARD_LOG:-}"

decide() { # $1 allow|deny  $2 reason
  [ -n "$LOG" ] && jq -cn --arg r "${ROLE:-orchestrator}" --arg t "$TOOL" --arg d "$1" --arg why "$2" \
    --argjson i "$(jq -c '.tool_input' <<<"$IN")" '{role:$r,tool:$t,decision:$d,reason:$why,input:$i}' >>"$LOG"
  jq -cn --arg d "$1" --arg why "$2" \
    '{hookSpecificOutput:{hookEventName:"PreToolUse",permissionDecision:$d,permissionDecisionReason:$why}}'
  exit 0
}

matches_any() { # $1 value, $2 space-separated glob list (backslash-escaped spaces)
  local v="$1" g
  eval "set -- $2"
  for g in "$@"; do [[ "$v" == $g ]] && return 0; done
  return 1
}

is_role() { [[ " $ROLES " == *" $1 "* ]]; }

# ---- write tools ---------------------------------------------------------------
check_write() {
  local p rel deny
  p=$(jq -r '.tool_input.file_path // .tool_input.notebook_path // ""' <<<"$IN")
  [ -z "$p" ] && decide deny "no target path"
  [[ "$p" != /* ]] && p="$ROOT/$p"
  p=$(realpath -m "$p")
  if [[ "$p" == "$ROOT"/* ]]; then rel="${p#"$ROOT"/}"
  elif [[ "$p" == /tmp/* ]]; then decide allow "temp path"
  else decide deny "write outside project: $p"; fi

  if [ -z "$ROLE" ]; then deny="$ORCH_DENY_WRITE"
  elif is_role "$ROLE"; then deny="${DENY_WRITE[$ROLE]}"
  else decide deny "subagent '$ROLE' is not a pipeline role; writes denied"; fi

  matches_any "$rel" "$deny" && decide deny "${ROLE:-orchestrator} may not write $rel (wall: $deny)"
  decide allow "${ROLE:-orchestrator} write $rel within wall"
}

# ---- Bash ----------------------------------------------------------------------
check_bash() {
  local cmd seg allow
  cmd=$(jq -r '.tool_input.command // ""' <<<"$IN")
  if [[ "$cmd" =~ ($HARD_DENY) ]]; then
    # orchestrator may commit only through stage-commit.sh, whose body the hook does not see
    decide deny "'${BASH_REMATCH[1]}' is reserved for stage-commit.sh"
  fi
  if [[ "$cmd" == *'$('* || "$cmd" == *'`'* ]]; then decide deny "command substitution not allowed"; fi

  if [ -z "$ROLE" ]; then allow="$ORCH_BASH_ALLOW"
  elif is_role "$ROLE"; then allow="${BASH_ALLOW[$ROLE]}"
  else decide deny "subagent '$ROLE' is not a pipeline role; Bash denied"; fi

  # strip harmless redirections, then split on && || ; |
  local c="$cmd"
  c="${c//2>&1/}"; c="${c//>\/dev\/null/}"; c="${c//2>\/dev\/null/}"
  [[ "$c" == *'>'* ]] && decide deny "output redirection not allowed (use Write/Edit so walls apply)"
  c=$(sed -E 's/(\&\&|\|\||;|\||\&)/\n/g' <<<"$c")
  while IFS= read -r seg; do
    seg=$(sed -E 's/^[[:space:]]+|[[:space:]]+$//g' <<<"$seg")
    [ -z "$seg" ] && continue
    if matches_any "$seg" "$READ_ONLY"; then
      [[ "$seg" =~ (^sed .*-i|-exec|-delete) ]] && decide deny "mutating flag in '$seg'"
      continue
    fi
    matches_any "$seg" "$allow" && continue
    decide deny "${ROLE:-orchestrator} may not run '$seg'"
  done <<<"$c"
  decide allow "${ROLE:-orchestrator} bash within allow list"
}

case "$TOOL" in
  Write|Edit|MultiEdit|NotebookEdit) check_write ;;
  Bash) check_bash ;;
  *) exit 0 ;;   # read tools, Task, etc.: defer to normal permission flow
esac
