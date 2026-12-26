#!/usr/bin/env bash
# Read-only cross-branch status: one line per pipeline/work-items/<id>/handoff.md
# found on any origin/feature/* branch. Writes nothing except remote-tracking refs (fetch).
# Only handoffs changed on the branch vs the integration branch are listed (STATUS_BASE, default origin/claude-101).
# Usage: status.sh [--no-fetch]
set -euo pipefail

usage() { echo "Usage: $(basename "$0") [--no-fetch]   (fetch origin, list work-item status per feature/* branch)"; }

FETCH=1
case "${1:-}" in
  "")         ;;
  --no-fetch) FETCH=0 ;;
  -h|--help)  usage; exit 0 ;;
  *)          usage >&2; exit 2 ;;
esac

APP_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
g() { git -C "$APP_DIR" "$@"; }
PFX=$(g rev-parse --show-prefix 2>/dev/null) || { echo "not a git repository: $APP_DIR" >&2; exit 1; }

if (( FETCH )); then
  GIT_TERMINAL_PROMPT=0 g fetch -q --prune origin 2>/dev/null \
    || echo "warning: git fetch failed — showing existing refs" >&2
fi

# Fields from one handoff: stage<TAB>open<TAB>date<TAB>feature
parse() {
  awk '
    /^## /                          { sec = $0; next }
    /^\*\*Feature:\*\*/             { v = $0; sub(/^\*\*Feature:\*\* */, "", v); sub(/ +$/, "", v); feat = v }
    /^\*\*Last updated:\*\*/        { v = $0; sub(/^\*\*Last updated:\*\* */, "", v); sub(/ +$/, "", v); date = v }
    sec == "## Status" && /^- \[[xX]\] / { v = substr($0, 7); sub(/ \(.*/, "", v); stage = v }
    sec == "## Open items" && /^- / && !/^- None/ { open++ }
    END { printf "%s\t%d\t%s\t%s\n", (stage ? stage : "-"), open, (date ? date : "-"), (feat ? feat : "-") }
  '
}

# Only handoffs the branch changed relative to the integration branch; inherited ones are not in flight there.
BASE="${STATUS_BASE:-origin/claude-101}"
if g rev-parse -q --verify "$BASE^{commit}" >/dev/null; then
  handoffs() { g diff --name-only --diff-filter=d "$BASE...$1" -- ":(top)${PFX}pipeline/work-items/"; }
else
  echo "warning: base '$BASE' not found — listing every handoff on each branch" >&2
  handoffs() { g ls-tree -r --full-tree --name-only "$1" -- "${PFX}pipeline/work-items/"; }
fi

rows=$(
  g for-each-ref --format='%(refname:short)' refs/remotes/origin/feature/ | while read -r ref; do
    { handoffs "$ref" | grep -E "^${PFX}pipeline/work-items/[0-9]+(-[a-z0-9-]+)?/handoff\.md\$" || true; } | while read -r path; do
        id=${path#"${PFX}pipeline/work-items/"}; id=${id%%/*}; id=$((10#${id%%-*}))
        IFS=$'\t' read -r stage open date feat < <(g show "$ref:$path" | parse)
        printf '%s\t#%-4s %-32s %-20s open:%-2s %-10s %s\n' \
          "$id" "$id" "${ref#origin/}" "$stage" "$open" "$date" "$feat"
      done
  done
)

if [[ -z "$rows" ]]; then
  echo "no in-flight work items"
  exit 0
fi
sort -t$'\t' -k1,1n -k2 <<<"$rows" | cut -f2-
