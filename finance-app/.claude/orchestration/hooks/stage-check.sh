#!/usr/bin/env bash
# FR-5 prototype — post-stage diff backstop. Catches writes the hook cannot see (e.g. via Bash).
# Usage: stage-check.sh <role> [base-ref=HEAD]   exit 0 clean, 1 wall violation (files listed).
set -uo pipefail
set -f
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$HERE/policy.sh"
ROLE="${1:?role}"; BASE="${2:-HEAD}"
[[ " $ROLES " == *" $ROLE "* ]] || { echo "unknown role $ROLE" >&2; exit 1; }
cd "$HERE/../../.." || exit 1   # project root (finance-app/)

bad=0
while IFS= read -r f; do
  [ -z "$f" ] && continue
  eval "set -- ${DENY_WRITE[$ROLE]}"
  for g in "$@"; do
    if [[ "$f" == $g ]]; then echo "WALL VIOLATION [$ROLE]: $f (matches $g)"; bad=1; fi
  done
done < <( { git diff --name-only --relative "$BASE"; git ls-files --others --exclude-standard; } | sort -u )
exit $bad
