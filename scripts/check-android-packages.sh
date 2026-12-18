#!/usr/bin/env bash
# Run after both variants have been built and all Android regression tests passed.
set -euo pipefail
cd "$(dirname "$0")/.."
revision="$(git log -1 --format=%H -- app core gradle gradle.properties gradlew build.gradle.kts settings.gradle.kts)"
[[ "$revision" =~ ^[a-f0-9]{40}$ ]]
dest=app/build/verified-android
mkdir -p "$dest"
for variant in debug release; do
    apk="app/build/outputs/apk/$variant/app-$variant.apk"
    "${ANDROID_HOME:?}/build-tools/34.0.0/apksigner" verify --verbose "$apk"
    python3 - "$apk" <<'PY'
from sys import argv
from zipfile import ZipFile

with ZipFile(argv[1]) as apk:
    dex = [name for name in apk.namelist() if name.endswith(".dex")]
    if not dex or any(b'euthopiar-unit-test-only' in apk.read(name) for name in dex):
        raise SystemExit("APK missing code or containing test configuration")
PY
    label=debug
    if [[ "$variant" == release ]]; then label=minified; fi
    cp "$apk" "$dest/Euthopiar-1.9.2-${revision:0:7}-$label.apk"
done
(
    cd "$dest"
    sha256sum "Euthopiar-1.9.2-${revision:0:7}-"{debug,minified}.apk > SHA256SUMS.txt
    sha256sum --check SHA256SUMS.txt
)
if [[ -n "${GITHUB_OUTPUT:-}" ]]; then printf 'revision=%s\n' "$revision" >> "$GITHUB_OUTPUT"; fi
