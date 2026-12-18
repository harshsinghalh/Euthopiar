#!/usr/bin/env bash
# Resume a failed upload without rebuilding, changing tags or publishing a release.
set -euo pipefail
kind=${1:?expected android or desktop}
run=${2:?expected workflow run ID}
[[ $kind =~ ^(android|desktop)$ && $run =~ ^[0-9]+$ ]]
repo=${GITHUB_REPOSITORY:?}
root=$(mktemp -d "${RUNNER_TEMP:?}/stage-verified.XXXXXXXX")
base="repos/$repo/actions/runs/$run"
gh api "$base" >"$root/run.json"
sha=$(jq -er --arg repo "$repo" '
    select(.event == "push" and .head_repository.full_name == $repo and .head_branch == "desktop-conversion"
      and .path == ".github/workflows/desktop-release.yml" and .status == "completed") | .head_sha' "$root/run.json")
[[ $sha =~ ^[0-9a-f]{40}$ ]]
git merge-base --is-ancestor "$sha" HEAD
gh api "$base/jobs?per_page=100" >"$root/jobs.json"
check_job() {
    jq -e --arg job "$1" --arg result "$2" \
        '[.jobs[] | select(.name == $job) | .conclusion] == [$result]' "$root/jobs.json" >/dev/null
}
check_job android success
if [[ $kind == android ]]; then
    check_job stage-android failure
    tag="android-check-${sha:0:7}"
else
    check_job stage-draft failure
    for os in ubuntu-24.04 ubuntu-24.04-arm windows-2025 windows-11-arm; do
        check_job "desktop ($os)" success
    done
    tag="desktop-dev-$run"
fi
verify_target() {
    gh release view "$tag" -R "$repo" --json isDraft,isPrerelease,targetCommitish,assets |
        jq -e --arg rev "$sha" '.isDraft and .isPrerelease and .targetCommitish == $rev and (.assets | length == 0)'
}
verify_target
if [[ $kind == android ]]; then
    gh run download "$run" -R "$repo" -n android-regression-builds -D "$root/staged"
    cd "$root/staged"
    sha256sum "Euthopiar-1.9.2-${sha:0:7}-"{debug,minified}.apk | cmp - SHA256SUMS.txt
    files=(SHA256SUMS.txt "Euthopiar-1.9.2-${sha:0:7}-"{debug,minified}.apk)
else
    gh run download "$run" -R "$repo" -p 'Euthopiar-development-*' -D "$root/checked"
    python3 scripts/collect-desktop-packages.py "$root/checked" "$root/staged"
    cd "$root/staged"
    test -s DEVELOPMENT.txt
    for cpu in amd64 arm64; do
        for format in deb AppImage tar.gz tar.zst; do test -s *_${cpu}.${format}; done
    done
    for cpu in x86_64 aarch64; do test -s *.${cpu}.rpm; done
    for cpu in x64 arm64; do
        for suffix in .msi .exe -portable.zip; do test -s *-${cpu}${suffix}; done
    done
    files=(*)
    [[ ${#files[@]} == 18 ]]
fi
sha256sum --check SHA256SUMS.txt
verify_target
gh release upload "$tag" -R "$repo" "${files[@]}"
gh release view "$tag" -R "$repo" --json isDraft,isPrerelease,targetCommitish,assets |
    jq -e --arg rev "$sha" --argjson n "${#files[@]}" \
        '.isDraft and .isPrerelease and .targetCommitish == $rev and (.assets | length == $n)'
