# Licensing and codec audit

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

> Euthopiar does **not** host or store any media. Content is provided by third-party plugins/sources added by the user. Please respect copyright laws in your country.

## Distribution decision

No project licence was found in revision 93c6361. A public fork and an Android AAR do not establish permission to redistribute the application, artwork, fonts, native libraries or a modified desktop build. Confirm those rights with the rights holders before publication. The desktop project does not link the Android QuickJS or Nuvio binaries. Their corresponding source, build configuration and redistribution terms are absent. No content, manifest repositories, API keys, login credentials or test videos are packaged.

## Playback

The current adapter calls libmpv's public C API through JNA. It needs window IDs, per-file request headers, hardware decoding selection, delay controls and explicit player lifetime management. Direct access permits these controls and an independently replaceable library. No Mediamp benchmark or full feature comparison has been performed.

Linux loads the replaceable system libmpv.so.2 first. If unavailable it can use libmpv.so.1 with client API 1.109 or newer in the 1.x series. The Windows loader requests libmpv-2.dll. Neither a codec pack nor a private FFmpeg build is included. Check the actual binary and all transitives for each architecture before bundling. Do not infer the licence from the OS or window system.

On this Debian 13 x86-64 test machine, Debian's libmpv2 reported mpv v0.40.0 and FFmpeg 7.1.5-0+deb13u1. The Debian copyright file labels the binary GPL-3+ due to linked components. libmpv's mpv-configuration property returned

```
-Dpython.bytecompile=-1 -Dlibmpv=true -Dbuild-date=false -Dcdda=enabled -Ddvdnav=enabled -Dsdl2=enabled -Ddvbin=enabled -Dprefix=/usr -Dlibdir=lib/x86_64-linux-gnu -Dlocalstatedir=/var -Dsysconfdir=/etc -Dbuildtype=plain -Dwrap_mode=nodownload
```

The system ffmpeg -buildconf output follows. This records the test environment only.

```

  configuration:
    --prefix=/usr
    --extra-version=0+deb13u1
    --toolchain=hardened
    --libdir=/usr/lib/x86_64-linux-gnu
    --incdir=/usr/include/x86_64-linux-gnu
    --arch=amd64
    --enable-gpl
    --disable-stripping
    --disable-libmfx
    --disable-omx
    --enable-gnutls
    --enable-libaom
    --enable-libass
    --enable-libbs2b
    --enable-libcdio
    --enable-libcodec2
    --enable-libdav1d
    --enable-libflite
    --enable-libfontconfig
    --enable-libfreetype
    --enable-libfribidi
    --enable-libglslang
    --enable-libgme
    --enable-libgsm
    --enable-libharfbuzz
    --enable-libmp3lame
    --enable-libmysofa
    --enable-libopenjpeg
    --enable-libopenmpt
    --enable-libopus
    --enable-librubberband
    --enable-libshine
    --enable-libsnappy
    --enable-libsoxr
    --enable-libspeex
    --enable-libtheora
    --enable-libtwolame
    --enable-libvidstab
    --enable-libvorbis
    --enable-libvpx
    --enable-libwebp
    --enable-libx265
    --enable-libxml2
    --enable-libxvid
    --enable-libzimg
    --enable-openal
    --enable-opencl
    --enable-opengl
    --disable-sndio
    --enable-libvpl
    --enable-libdc1394
    --enable-libdrm
    --enable-libiec61883
    --enable-chromaprint
    --enable-frei0r
    --enable-ladspa
    --enable-libbluray
    --enable-libcaca
    --enable-libdvdnav
    --enable-libdvdread
    --enable-libjack
    --enable-libpulse
    --enable-librabbitmq
    --enable-librist
    --enable-libsrt
    --enable-libssh
    --enable-libsvtav1
    --enable-libx264
    --enable-libzmq
    --enable-libzvbi
    --enable-lv2
    --enable-sdl2
    --enable-libplacebo
    --enable-librav1e
    --enable-pocketsphinx
    --enable-librsvg
    --enable-libjxl
    --enable-shared
```

Ubuntu 22.04 ships libmpv1 0.34.1 with client API 1.109. This version uses the BT.2390 tone mapper. Debian 12 and Ubuntu 24.04 provide libmpv2. On Fedora check the distribution's mpv-libs and ffmpeg-free codec coverage. Users who require additional codecs can evaluate RPM Fusion where permitted. On Arch depend on mpv and check the runtime ABI after soname changes. Never replace the system's libraries automatically.

On Windows verify a reproducible mpv build with -Dgpl=false, the effective FFmpeg configure output, codec dependencies, CRT and licence texts before classifying a build as LGPL. Check for --enable-gpl, --enable-version3, --enable-nonfree and non-redistributable dependencies. A single build flag is insufficient. Preserve user replacement of dynamically linked libraries.

## Release evidence still required

Collect copyright notices, exact licence texts and any required corresponding-source offers for JBR, Kotlin, Compose, Skiko, JNA, Room, bundled SQLite, Bouncy Castle, OkHttp, application assets and all bundled native components under LICENSES/ in the distribution. Retain build recipes and sources for every copyleft binary. Verify the package contents match the bill of materials. The current branch is for development and testing.

## Windows native test inventory

The hosted CI job downloads a dependency into RUNNER_TEMP solely to test the Windows adapter. Its contents are excluded from the application image and from the uploaded reports. The [upstream build](https://github.com/zhongfly/mpv-winbuild/actions/runs/50047937984) produced the [2026-12-17 artifacts](https://github.com/zhongfly/mpv-winbuild/releases/tag/2026-12-17-af46702b05) from mpv af46702b0501c33c3affee36bd0b2ea871528b83. Both DLLs report -Dgpl=false. The corresponding FFmpeg executable built by each job has --enable-version3 and includes libdav1d. Do not label the combined runtime LGPL-2.1. The companion executable is evidence of its own configuration. Static linkage and link-time optimization prevent a complete independent verification of the embedded FFmpeg objects from DLL strings. Before distribution verify the build graph, source and relinking obligations, dependencies and patent policy for the actual release runtime.

### x86_64

* `mpv-dev-lgpl-x86_64-20261217-git-af46702b05.7z` SHA-256 `8731bbbfa08b2359b45eb53579ac22e37c1637cbf1bcdafd10f423db8ff1f61c`
* `libmpv-2.dll` SHA-256 `47e91ba3beb236414e1567e6c87d4f99b664ec1de9823f837fbdf90e197df0dc`
* `ffmpeg-lgpl-x86_64-git-56e11dfd4.7z` SHA-256 `b654e41574d46b1504033ecf364d6c2f508764c7e8b2a91075de2e5ac1d9678b`
* `ffmpeg.exe` SHA-256 `f9a2f69570df6ab5b58d8a8f1590b6141edaf4873b69708c4fe080b68e561074`

The following lines are the extracted mpv and companion FFmpeg build flags.

```
-Dprefix=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/build64/install/x86_64-w64-mingw32 -Dlibdir=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/build64/install/x86_64-w64-mingw32/lib -Ddefault_library=shared -Dprefer_static=true -Dgpl=false -Ddebug=true -Db_ndebug=true -Doptimization=3 -Db_lto=true -Db_lto_mode=thin -Dcplayer=false -Dlibmpv=true -Dpdf-build=disabled -Dlua=enabled -Djavascript=enabled -Dsdl2-gamepad=enabled -Dlibarchive=enabled -Dlibbluray=enabled -Ddvdnav=disabled -Duchardet=enabled -Drubberband=disabled -Dlcms2=enabled -Dopenal=disabled -Dspirv-cross=enabled -Dvulkan=enabled -Dvapoursynth=enabled -Dsubrandr=enabled -Dsixel=enabled -Dgl=enabled -Degl-angle=enabled -Dlibcurl=enabled -Dc_args=-Wno-error=int-conversion --cross-file=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/build64/meson_cross.txt
--cross-prefix=x86_64-w64-mingw32- --prefix=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/build64/install/x86_64-w64-mingw32 --arch=x86_64 --target-os=mingw32 --pkg-config-flags=--static --enable-cross-compile --enable-runtime-cpudetect --enable-version3 --enable-vapoursynth --enable-libass --enable-libbluray --enable-libfreetype --enable-libfribidi --enable-libfontconfig --enable-libharfbuzz --enable-libmodplug --enable-libopenmpt --enable-libmp3lame --enable-lcms2 --enable-libopus --enable-libsoxr --enable-libspeex --enable-libvorbis --enable-libbs2b --enable-libvpx --enable-libwebp --enable-libaom --enable-libsvtav1 --enable-libdav1d --enable-libuavs3d --enable-libzimg --enable-openssl --enable-libxml2 --enable-libmysofa --enable-libvpl --enable-libjxl --enable-libplacebo --enable-libaribcaption --enable-cuda-llvm --enable-cuvid --enable-nvdec --enable-nvenc --enable-amf --enable-openal --disable-doc --disable-ffplay --disable-ffprobe --enable-vaapi --disable-vdpau --disable-videotoolbox --disable-decoder=libaom_av1 --enable-lto=thin --extra-cflags='-Wno-error=int-conversion' --extra-libs=-lc++
```

### aarch64

* `mpv-dev-lgpl-aarch64-20261217-git-af46702b05.7z` SHA-256 `8d4c5872a61096f6164fde061c9b34f0832b054bda74647d89991a53dadd5cf4`
* `libmpv-2.dll` SHA-256 `201593cdfd0934d81e6e31269990fd3233c75c640f9a28319e6b690ee2a70b59`
* `ffmpeg-lgpl-aarch64-git-56e11dfd4.7z` SHA-256 `f185979353f4b0441ae714662aac6c033b64d5004fe90b9dd566462f7814b521`
* `ffmpeg.exe` SHA-256 `50734889d3b4fbf53324ab2d28bd31285403cd1245f7cce71c669e0a53ebf690`

The following lines are the extracted mpv and companion FFmpeg build flags.

```
-Dprefix=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/buildaarch64/install/aarch64-w64-mingw32 -Dlibdir=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/buildaarch64/install/aarch64-w64-mingw32/lib -Ddefault_library=shared -Dprefer_static=true -Dgpl=false -Ddebug=true -Db_ndebug=true -Doptimization=3 -Db_lto=true -Db_lto_mode=thin -Dcplayer=false -Dlibmpv=true -Dpdf-build=disabled -Dlua=enabled -Djavascript=enabled -Dsdl2-gamepad=enabled -Dlibarchive=enabled -Dlibbluray=enabled -Ddvdnav=disabled -Duchardet=enabled -Drubberband=disabled -Dlcms2=enabled -Dopenal=disabled -Dspirv-cross=enabled -Dvulkan=enabled -Dvapoursynth=enabled -Dsubrandr=enabled -Dsixel=enabled -Dgl=disabled -Degl-angle=disabled -Dlibcurl=enabled -Dc_args=-Wno-error=int-conversion --cross-file=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/buildaarch64/meson_cross.txt
--cross-prefix=aarch64-w64-mingw32- --prefix=/__w/mpv-winbuild/mpv-winbuild/mpv-winbuild-cmake/buildaarch64/install/aarch64-w64-mingw32 --arch=aarch64 --target-os=mingw32 --pkg-config-flags=--static --enable-cross-compile --enable-runtime-cpudetect --enable-version3 --enable-vapoursynth --enable-libass --enable-libbluray --enable-libfreetype --enable-libfribidi --enable-libfontconfig --enable-libharfbuzz --enable-libmodplug --enable-libopenmpt --enable-libmp3lame --enable-lcms2 --enable-libopus --enable-libsoxr --enable-libspeex --enable-libvorbis --enable-libbs2b --enable-libvpx --enable-libwebp --enable-libaom --enable-libsvtav1 --enable-libdav1d --enable-libzimg --enable-openssl --enable-libxml2 --enable-libmysofa --enable-libvpl --enable-libjxl --enable-libplacebo --enable-libaribcaption --enable-cuda-llvm --enable-cuvid --enable-nvdec --enable-nvenc --enable-amf --enable-openal --disable-doc --disable-ffplay --disable-ffprobe --enable-vaapi --disable-vdpau --disable-videotoolbox --disable-decoder=libaom_av1 --enable-lto=thin --extra-cflags='-Wno-error=int-conversion' --extra-libs=-lc++
```

## Linux media controls

The MPRIS adapter uses dbus-java 5.2.2 under the MIT licence. Its Linux transport uses junixsocket 2.10.1 under Apache 2.0. The staging audit checks the retained JNI library for executable stack, missing dependencies and development RPATHs. See [dbus-java](../LICENSES/dbus-java-MIT.txt), [junixsocket](../LICENSES/junixsocket.txt) and the [Apache licence text](../LICENSES/AndroidX-Apache-2.0.txt). The native socket transport is Linux-only.

## Windows runtime preflight

The PE import tables of the two pinned files above list `vulkan-1.dll` as a direct dependency. Windows loads it before mpv can select a hardware decoder or fall back to FFmpeg. A machine without the matching Vulkan loader can fail the native check even if all codecs would run on its CPU. Use the vendor driver or an appropriate supported runtime. Both DLLs also import the Windows Universal CRT API sets. The x64 file imports OpenGL32.dll.

The x64 file (machine 0x8664) has 47 imports and the ARM64 file (0xaa64) has 46 imported modules. The x64 list was checked with `objdump -p`. The installed GNU objdump lacked ARM64 PE support, so the COFF header, section map and PE32+ import directory were read directly from both files. Both DLL digests matched the pinned values. The hosted Windows tests check the complete load on their two runners. These checks do not establish the availability of the Vulkan loader on all supported Windows hosts or authorize redistribution.

## TV Companion libraries

The desktop module adds JmDNS 3.6.5, ZXing core 3.5.4 and Ktor Server CIO and WebSockets 3.6.3. See [the packaged license summary](../LICENSES/TV-Companion.txt) and the Apache License 2.0 text in LICENSES. Tests use generated pairing material and local services. No preconfigured device, addon, token or media file is required.

## JNA dispatcher placement

The Linux packages built from 267cbf7 place the selected libjnidispatch.so under lib/app. It is the architecture-specific binary from the net.java.dev.jna:jna:5.18.1 dependency. The image preparation step removes the native payloads from the Linux copy of that JAR, preserving the Java classes and META-INF/LICENSE. This lets the installed UI and player use a cache on a non-executable filesystem. On Windows the matching DLL stays inside the platform-specific JAR.

The upstream JAR's license file declares `Apache-2.0 OR LGPL-2.1-or-later`. The package includes the Apache 2.0 text in LICENSES/AndroidX-Apache-2.0.txt. Preserve the JNA license and native dependency notices in any redistribution. The following SHA-256 values identify the **upstream inputs** for verification. The digest of each output JAR will differ because the packaging step strips unneeded binaries.

| Input | SHA-256 |
| --- | --- |
| [JNA 5.18.1](https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.18.1/jna-5.18.1.jar) | `260c4b1e22b1db9e110ee441c4f13ce115f841fa48c41d78750986214b395557` |
| Linux x64 dispatcher | `ca07953d595210082339753d9e818a1fdb40509a17a41914d9a2cb0d2df6b6af` |
| Linux ARM64 dispatcher | `f18fa2c973b2b9ea2dfa6d36d397e0bb743aa2aa09876e2a3b8c87a5e67bf8b6` |
| Windows x64 dispatcher | `5a7ff949f6d93d86491eb5b26b1cfc60051168a60622650224b89995ac420023` |
| Windows ARM64 dispatcher | `b8f98be314234cf12b5b46c29652f70c0f6abb93ae19b63d3fe2692062aa699d` |

## Linux outline emoji for subtitles

The Linux playback worker uses the unmodified Noto Emoji variable font from [Google Fonts revision b979dba](https://github.com/google/fonts/tree/b979dba422e445492b0eb9951ac52ee0b4d648c3/ofl/notoemoji). The filename in this repository is `NotoEmoji.ttf`. The upstream filename is `NotoEmoji[wght].ttf`.

Copyright 2013 Google LLC. Distributed under the SIL Open Font License 1.1. The [complete license](../packaging/linux/subtitle-fonts/OFL.txt) travels with the font in lib/app/resources/subtitle-fonts. The Linux package test verifies SHA-256 `de6c18832938afc99caf132b39d6a30a19bac7f2e812e28db2535b4608d27551` for the font and `79d348cb5161481f603dcda564fb129a9b2c11d7012dcad820af045fed75c020` for the packaged license. The license copy omits a trailing space on line 21 of the upstream text. This permission applies to the font. Project and media redistribution still require the separate reviews above.

## Windows system media bridge

The Windows app builds `app/euthopiar_smtc.dll` from `native/windows-media/controls.cpp` using the Windows SDK C++/WinRT projection and the static MSVC runtime. Its API imports resolve to Windows components, including COM and OLE Automation. It does not link libmpv or FFmpeg. The bridge is included in each Windows package. The controller built from `tests/stress/smtc-observer.cpp` is a test tool and must remain outside the image.

The Windows SDK and Visual Studio are build prerequisites. Check the applicable SDK terms and Visual Studio redistribution rights for the build environment before public distribution. The bridge adds no codec redistribution permission. Windows development packages continue to use an external, user-supplied libmpv runtime.
