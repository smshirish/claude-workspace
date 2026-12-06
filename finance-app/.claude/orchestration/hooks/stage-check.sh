#!/usr/bin/env bash
# Post-stage diff backstop: catches writes the PreToolUse hook cannot see (e.g. made through Bash).
# Content-based, so uncommitted work from earlier stages (e.g. failed Dev attempts) is not blamed
# on the current stage.
#   stage-check.sh snapshot <file>         record hash of every dirty/untracked file
#   stage-check.sh check <role> <file>     exit 0 clean, 1 = wall violation (files listed on stdout)
set -uo pipefail
set -f
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$HERE/policy.sh"
cd "$HERE/../../.." || exit 1   # project root (finance-app/)

state() { # "<hash> <path>" for every modified, deleted or untracked (non-ignored) file, staged or not
  { git ls-files -m -d -o --exclude-standard; git diff --name-only HEAD --; } | sort -u | while IFS= read -r f; do
    if [ -e "$f" ]; then echo "$(git hash-object "$f") $f"; else echo "DELETED $f"; fi
  done
}

case "${1:-}" in
  snapshot) state >"${2:?snapshot file}" ;;
  check)
    ROLE="${2:?role}"; SNAP="${3:?snapshot file}"
    [[ " $ROLES " == *" $ROLE "* ]] || { echo "unknown role $ROLE" >&2; exit 1; }
    bad=0
    # changed during the stage = lines present in exactly one of before/after (by path)
    while IFS= read -r f; do
      [ -z "$f" ] && continue
      if [ -n "${CREATE_ONLY[$ROLE]:-}" ] && ! git cat-file -e "HEAD:./$f" 2>/dev/null; then
        eval "set -- ${CREATE_ONLY[$ROLE]}"; skip=0
        for g in "$@"; do [[ "$f" == $g ]] && skip=1; done
        (( skip )) && continue
      fi
      s=$(shadow_of "$f")
      [ -n "$s" ] && [ -e "$f" ] && [ -e "$s" ] && { echo "WALL VIOLATION [$ROLE]: $f shadows $s"; bad=1; }
      eval "set -- ${DENY_WRITE[$ROLE]}"
      for g in "$@"; do
        [[ "$f" == $g ]] && { echo "WALL VIOLATION [$ROLE]: $f (matches $g)"; bad=1; }
      done
    done < <(diff <(sort "$SNAP") <(state | sort) | sed -nE 's/^[<>] [^ ]+ (.*)$/\1/p' | sort -u)
    exit $bad ;;
  *) echo "usage: stage-check.sh snapshot <file> | check <role> <file>" >&2; exit 1 ;;
esac
