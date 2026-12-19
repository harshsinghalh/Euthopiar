#!/usr/bin/env bash
# Exercise all paths in disposable repositories without network or user credentials.
set -euo pipefail
script="$(cd "$(dirname "$0")" && pwd)/integrate.sh"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
export GITHUB_OUTPUT="$tmp/outputs"
export GIT_AUTHOR_NAME=Fixture GIT_AUTHOR_EMAIL=fixture@example.invalid
export GIT_COMMITTER_NAME=Fixture GIT_COMMITTER_EMAIL=fixture@example.invalid
cd "$tmp"
git init --quiet --initial-branch=main base
cd base
echo original >player.txt
git add .
git commit -qm original
git clone -q . ../fork
cd ../fork
echo glass >player.txt
git commit -qam glass
saved=$(git rev-parse HEAD)
bash "$script" "$tmp/base"
test ! -s "$GITHUB_OUTPUT"
cd ../base
echo codec >decoder.txt
git add .
git commit -qm decoder
cd ../fork
bash "$script" "$tmp/base"
test "$(cat decoder.txt)" = codec
test "$(cat player.txt)" = glass
grep -q '^branch=integration/euthopiar-' "$GITHUB_OUTPUT"
test "$(git rev-parse main)" = "$saved"
git switch -q main
cd ../base
echo incoming >player.txt
git commit -qam overlap
cd ../fork
for scenario in overlap automation; do
    if [ "$scenario" = automation ]; then
        git switch -q main
        mkdir -p ../base/.github/workflows
        echo test >../base/.github/workflows/release.yml
        git -C ../base add .
        git -C ../base commit -qm workflow
    fi
    : > "$GITHUB_OUTPUT"
    if bash "$script" "$tmp/base"; then echo "Expected blocked $scenario"; exit 1; fi
    if grep -q '^branch=' "$GITHUB_OUTPUT"; then exit 1; fi
    test "$(git rev-parse HEAD)" = "$saved"
    test "$(git rev-parse main)" = "$saved"
    test -z "$(git status --porcelain)"
    test "$(cat player.txt)" = glass
    test ! -e .git/MERGE_HEAD
done
echo "Passed no changes, isolated merge, conflict rollback, automation guard."
