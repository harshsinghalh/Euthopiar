#!/usr/bin/env bash
# Pin both executables. Upstream's continuous tag changes in place.
set -euo pipefail
app=${1:?AppDir required}
out=${2:?Output path required}
ARCH=$(uname -m)
case "$ARCH" in
    x86_64)
        tool=e8c1169c4af66c3184d7ee110713d4be04befe671fa358e2c1591ee840553b03
        runtime=617aa77314d57c8b8e4fae9c3f0b35af7b30d5529cb69e98f64f92510ed98a46 ;;
    aarch64)
        tool=d6a061996de690434996c2a523eafedd0a23780aaf02d69ce364537e71607e94
        runtime=9a72a744d221576c9347ec074243acc5c3c7568896b12714e0e82e9f0bf47900 ;;
    *) exit 2 ;;
esac
cache="${APPIMAGE_TOOLS:-$PWD/desktop/build/appimage-tools}"
mkdir -p "$cache"
fetch() {
    local repo=$1 filename=$2 sha=$3
    if [[ ! -f "$cache/$filename" ]]; then
        curl -fsSL --retry 2 "https://github.com/AppImage/$repo/releases/download/continuous/$filename" -o "$cache/$filename"
    fi
    (cd "$cache" && printf '%s  %s\n' "$sha" "$filename" | sha256sum -c -)
}
fetch appimagetool "appimagetool-$ARCH.AppImage" "$tool"
fetch type2-runtime "runtime-$ARCH" "$runtime"
chmod +x "$cache/appimagetool-$ARCH.AppImage"
chmod -R a+rX "$app"
export ARCH
"$cache/appimagetool-$ARCH.AppImage" --appimage-extract-and-run --runtime-file "$cache/runtime-$ARCH" "$app" "$out"
