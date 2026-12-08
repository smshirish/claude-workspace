#!/usr/bin/env bash
# Push <branch>, merge it into claude-101 (--no-ff) and push claude-101 (#23, FR-8).
# The merge runs in a temporary worktree: the caller's checkout and working tree are never touched.
# Idempotent: a branch already merged into claude-101 is only pushed.
# Usage: tools/ai/merge_branch.sh <branch> <issue#>
# Exit 0 merged (or already merged) and pushed; 1 failed (message on stderr; conflicting merge aborted).
# MERGE_STEPS=1: print "step: <name>" on stdout before each step (orchestrate.sh records it, FR-10).
set -euo pipefail
export GIT_TERMINAL_PROMPT=0
TARGET=claude-101
die() { echo "merge_branch: $*" >&2; exit 1; }
step() { [[ "${MERGE_STEPS:-}" != 1 ]] || echo "step: $1"; }
(( $# == 2 )) && [[ "$2" =~ ^[0-9]+$ ]] || die "usage: merge_branch.sh <branch> <issue#>"
BR="$1"; ITEM="$2"

git rev-parse -q --verify "refs/heads/$BR" >/dev/null || die "no local branch '$BR'"
if [[ "$(git branch --show-current)" == "$BR" ]] && ! git diff --quiet HEAD; then
  die "uncommitted changes on '$BR' would not be merged — commit them first"
fi

step push-branch
err=$(git push -q -u origin "$BR" 2>&1) || die "push of '$BR' failed: ${err%%$'\n'*}"

step update-claude-101
# Fast-forward local claude-101 to origin without a checkout; git refuses if they diverged.
if git ls-remote -q --exit-code origin "refs/heads/$TARGET" >/dev/null 2>&1; then
  err=$(git fetch -q origin "$TARGET:$TARGET" 2>&1) || \
    die "cannot fast-forward local '$TARGET' to origin/$TARGET (diverged?): ${err%%$'\n'*}"
fi
git rev-parse -q --verify "refs/heads/$TARGET" >/dev/null || die "no '$TARGET' branch locally or on origin"

if git merge-base --is-ancestor "$BR" "$TARGET"; then
  msg="already merged $BR into $TARGET"
else
  step merge
  WT=$(mktemp -d)
  trap 'git worktree remove --force "$WT" >/dev/null 2>&1 || true; rm -rf "$WT"; git worktree prune' EXIT
  err=$(git worktree add -q "$WT" "$TARGET" 2>&1) || \
    die "cannot check out '$TARGET' in a temporary worktree (checked out elsewhere?): ${err%%$'\n'*}"
  if ! git -C "$WT" merge -q --no-ff -m "Merge $BR (#$ITEM) into $TARGET" "$BR" >/dev/null 2>&1; then
    conflicts=$(git -C "$WT" diff --name-only --diff-filter=U | tr '\n' ' ')
    git -C "$WT" merge --abort >/dev/null 2>&1 || true
    die "merge of '$BR' into '$TARGET' conflicts (aborted, $TARGET unchanged): ${conflicts:-see git output}"
  fi
  msg="merged $BR into $TARGET"
fi

step push-claude-101
err=$(git push -q origin "$TARGET" 2>&1) || \
  die "push of '$TARGET' failed (merge kept locally; re-run to push): ${err%%$'\n'*}"
echo "$msg ($(git rev-parse --short "$TARGET")), pushed"
