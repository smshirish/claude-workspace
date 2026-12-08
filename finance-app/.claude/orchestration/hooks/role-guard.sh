#!/usr/bin/env bash
# PreToolUse hook: per-role write walls + whole-command Bash allow lists. Evaluated by the harness,
# not the model. Registered in every settings/<role>.settings.json.
# Role = $ROLE_GUARD_ROLE (exported by orchestrate.sh per stage; also covers any subagent the stage
# spawns, which inherits the stage's walls). Falls back to hook input agent_type. No role → no opinion.
set -uo pipefail
set -f   # globs in policy are patterns, never filename expansions
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$HERE/policy.sh"

IN="$(cat)"
TOOL=$(jq -r '.tool_name // ""' <<<"$IN")
ROLE="${ROLE_GUARD_ROLE:-$(jq -r '.agent_type // ""' <<<"$IN")}"
[[ " $ROLES " == *" $ROLE "* ]] || exit 0
ROOT="${CLAUDE_PROJECT_DIR:-$(jq -r '.cwd // ""' <<<"$IN")}"
LOG="${ROLE_GUARD_LOG:-}"

decide() { # $1 allow|deny  $2 reason
  [ -n "$LOG" ] && jq -cn --arg r "$ROLE" --arg t "$TOOL" --arg d "$1" --arg why "$2" \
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

check_write() {
  local p rel
  p=$(jq -r '.tool_input.file_path // .tool_input.notebook_path // ""' <<<"$IN")
  [ -z "$p" ] && decide deny "no target path"
  [[ "$p" != /* ]] && p="$ROOT/$p"
  p=$(realpath -m "$p")
  if [[ "$p" == "$ROOT"/* ]]; then rel="${p#"$ROOT"/}"
  elif [[ "$p" == /tmp/* ]]; then decide allow "temp path"
  else decide deny "write outside project: $p"; fi
  [[ "$rel" == "$TEST_SRC"* && -e "$ROOT/$(shadow_of "$rel")" ]] \
    && decide deny "$rel would shadow production class $(shadow_of "$rel"); test the real class instead"
  if matches_any "$rel" "${DENY_WRITE[$ROLE]}"; then
    matches_any "$rel" "${CREATE_ONLY[$ROLE]:-}" && ! git -C "$ROOT" cat-file -e "HEAD:./$rel" 2>/dev/null \
      && decide allow "$ROLE may create $rel (create-only: not in HEAD)"
    decide deny "$ROLE may not write $rel (wall: ${DENY_WRITE[$ROLE]})"
  fi
  decide allow "$ROLE write $rel within wall"
}

check_git_rm() { # $1 one Bash segment starting with 'git rm' → allow-continue (return 0) or deny
  local a only_flags=1 n=0
  [ -z "${DELETE_ALLOW[$ROLE]:-}" ] && decide deny "$ROLE may not delete files"
  for a in ${1#git rm}; do
    if (( only_flags )) && [[ "$a" == -* ]]; then
      [ "$a" = "--" ] && { only_flags=0; continue; }
      [[ "$a" =~ ^(-q|--quiet|-r|-f)$ ]] || decide deny "git rm flag '$a' not allowed"
      continue
    fi
    n=$((n+1))
    [[ "$a" == *[\*\?\[]* || "$a" == *..* || "$a" == /* ]] && decide deny "git rm path '$a' must be explicit and repo-relative"
    matches_any "$a" "${DELETE_ALLOW[$ROLE]}" || decide deny "$ROLE may not delete $a (allowed: ${DELETE_ALLOW[$ROLE]})"
  done
  (( n )) || decide deny "git rm without a path"
}

check_bash() {
  local cmd seg c
  cmd=$(jq -r '.tool_input.command // ""' <<<"$IN")
  [[ "$cmd" =~ ($HARD_DENY) ]] && decide deny "'${BASH_REMATCH[1]}' is reserved for the orchestrator"
  [[ "$ROLE" != e2e-agent && "$cmd" == *spring-boot:run* ]] && decide deny "$ROLE may not start the app"
  c="$cmd"
  c=$(sed -E 's/\$\((lsof|pgrep|pwd)[^)]*\)/X/g' <<<"$c")          # benign substitutions (PID lookup)
  [[ "$c" == *'$('* || "$c" == *'`'* ]] && decide deny "command substitution not allowed"
  c=$(sed -E 's#[0-9]?>>?&?[[:space:]]*(/dev/null|/tmp/[^[:space:];&|]*)##g; s/[0-9]>&[0-9]//g' <<<"$c")
  [[ "$c" == *'>'* ]] && decide deny "output redirection into the project not allowed (use Write/Edit so walls apply)"
  c=$(sed -E 's/(\&\&|\|\||;|\||\&)/\n/g' <<<"$c")
  while IFS= read -r seg; do
    seg=$(sed -E 's/^[[:space:]]+|[[:space:]]+$//g' <<<"$seg")
    [ -z "$seg" ] && continue
    seg="${seg#"$ROOT/.claude/hooks/runlog.py -- "}"   # runlog wrapper (ADR-0004): check the wrapped command
    if matches_any "$seg" "$SHARED"; then
      [[ "$seg" =~ (^sed .*-i|-exec|-delete) ]] && decide deny "mutating flag in '$seg'"
      continue
    fi
    [[ "$seg" == "git rm "* ]] && { check_git_rm "$seg"; continue; }
    matches_any "$seg" "${BASH_ALLOW[$ROLE]}" && continue
    decide deny "$ROLE may not run '$seg'"
  done <<<"$c"
  decide allow "$ROLE bash within allow list"
}

case "$TOOL" in
  Write|Edit|MultiEdit|NotebookEdit) check_write ;;
  Bash) check_bash ;;
  *) exit 0 ;;
esac
