#!/usr/bin/env bash
# Pure Git integration. Never run incoming code with a write token.
set -euo pipefail
base=$(git rev-parse HEAD)
remote=${1:-https://github.com/TheARCreactorGUY/Euthopiar.git}
git fetch --no-tags "$remote" main
upstream=$(git rev-parse FETCH_HEAD)
if git merge-base --is-ancestor "$upstream" HEAD; then
  echo "Upstream already integrated"
  exit 0
fi
common=$(git merge-base HEAD "$upstream") || { echo "History diverged. Manual review required."; exit 1; }
branch=integration/euthopiar-${upstream:0:12}
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then echo "upstream=$upstream" >> "$GITHUB_OUTPUT"; fi
if ! git diff --quiet "$common" "$upstream" -- .github/workflows .github/actions edition sakuga.properties; then
  echo "Upstream touched automation or release metadata. Review before importing."
  exit 1
fi
git switch -c "$branch"
if ! git -c core.hooksPath=/dev/null merge --no-edit --no-ff "$upstream"; then
  git diff --name-only --diff-filter=U | tee /tmp/euthopiar-conflicts.txt
  git merge --abort
  test "$(git rev-parse HEAD)" = "$base"
  echo "Unresolved upstream changes. Stable code left intact."
  exit 1
fi
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then echo "branch=$branch" >> "$GITHUB_OUTPUT"; fi
echo "Candidate $branch"
