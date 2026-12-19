#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "$(uname -m)" in
    x86_64) arch=amd64 ;;
    aarch64) arch=arm64 ;;
    *) echo "Unsupported CPU" >&2; exit 2 ;;
esac
scripts/run-stress-matrix.sh
version=1.9.2~desktop.dev1
export SOURCE_DATE_EPOCH="${SOURCE_DATE_EPOCH:-$(git log -1 --format=%ct)}"
out="$PWD/desktop/build/packages/$arch"
mkdir -p "$out"
stage=$(mktemp -d "$PWD/desktop/build/stage.XXXXXX")
app="$stage/Euthopiar"
cp -a desktop/build/compose/binaries/main/app/Euthopiar "$app"
python3 scripts/audit-image.py "$app"
cp -a LICENSES "$app/"
fonts="$app/lib/app/resources/subtitle-fonts"
mkdir -p "$fonts"
cp -a packaging/linux/subtitle-fonts/. "$fonts/"
python3 tests/stress/subtitle_fonts.py "$fonts"
desktop=com.euthopiar.Desktop
image=packaging/linux/$desktop.desktop
icon="App logo/Official_Application_logo.png"
base="euthopiar_${version}_${arch}"
make_tree() {
    local root=$1
    mkdir -p "$root/opt" "$root/usr/bin"
    cp -a "$app" "$root/opt/Euthopiar"
    install -Dm644 "$image" "$root/usr/share/applications/$desktop.desktop"
    install -Dm644 "packaging/linux/$desktop.metainfo.xml" "$root/usr/share/metainfo/$desktop.metainfo.xml"
    install -Dm644 "$icon" "$root/usr/share/icons/hicolor/1024x1024/apps/$desktop.png"
    ln -s ../../opt/Euthopiar/bin/Euthopiar "$root/usr/bin/euthopiar"
}
make_tree "$stage/linux"
deb="$stage/linux"
mkdir -p "$deb/DEBIAN"
cat > "$deb/DEBIAN/control" <<CONTROL
Package: euthopiar
Version: $version
Section: video
Priority: optional
Architecture: $arch
Maintainer: Euthopiar desktop development <noreply@users.noreply.github.com>
Depends: libmpv2 | libmpv1 (>= 0.34.1), libgtk-3-0 | libgtk-3-0t64, libgl1, libfontconfig1, libx11-6, libxext6, libxi6, libxrender1, libxtst6, libasound2 | libasound2t64, libsecret-tools, libwayland-client0, libpipewire-0.3-0 | libpipewire-0.3-0t64
Recommends: fonts-noto-core, fonts-noto-cjk, fonts-noto-color-emoji
Description: Euthopiar desktop development build
 Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.
CONTROL
chmod -R a+rX "$deb"
if command -v dpkg-deb >/dev/null; then
    dpkg-deb --root-owner-group -Zxz -z3 --build "$deb" "$out/$base.deb"
fi
if [[ "${RPM:-0}" == 1 ]]; then
    top="$stage/rpmbuild"
    mkdir -p "$top"/{BUILD,BUILDROOT,RPMS,SOURCES,SPECS,SRPMS}
    rpmbuild -bb --define "_topdir $top" --define "staged $deb" packaging/linux/euthopiar.spec
    find "$top/RPMS" -name '*.rpm' -exec cp '{}' "$out/" \;
fi
if [[ "${APPIMAGE:-0}" == 1 ]]; then
    mkdir -p "$stage/AppDir"
    cp -a "$deb"/{usr,opt} "$stage/AppDir/"
    cp "$image" "$stage/AppDir/"
    cp "$icon" "$stage/AppDir/$desktop.png"
    ln -s opt/Euthopiar/bin/Euthopiar "$stage/AppDir/AppRun"
    scripts/appimage.sh "$stage/AppDir" "$out/$base.AppImage"
fi
if [[ -n "${FLATPAK_RUNTIME_DIR:-}" ]]; then
    test -f "$FLATPAK_RUNTIME_DIR/lib/libmpv.so.2"
    flat="$stage/flatpak"
    mkdir -p "$flat/flatpak-input"
    cp -a "$app" "$flat/flatpak-input/"
    cp -a "$FLATPAK_RUNTIME_DIR" "$flat/flatpak-input/codecs"
    cp "$image" "packaging/linux/$desktop.metainfo.xml" "packaging/linux/$desktop.yml" "$flat/"
    flatpak-builder --repo="$flat/repo" "$flat/build" "$flat/$desktop.yml"
    flatpak build-bundle "$flat/repo" "$out/$base.flatpak" "$desktop"
fi
mkdir "$app/bin/EuthopiarData"
tar --sort=name --mtime="@$SOURCE_DATE_EPOCH" --owner=0 --group=0 --numeric-owner -C "$stage" -cf - Euthopiar | gzip -n > "$out/$base.tar.gz"
if command -v zstd >/dev/null; then
    gzip -dc "$out/$base.tar.gz" | zstd -q -f -o "$out/$base.tar.zst"
fi
python3 scripts/audit-image.py --checksums "$out"
(cd "$out" && sha256sum -c SHA256SUMS.txt)
