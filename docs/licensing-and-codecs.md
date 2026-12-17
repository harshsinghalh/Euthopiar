# Licensing and codec audit

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

> Euthopiar does **not** host or store any media. Content is provided by third-party plugins/sources added by the user. Please respect copyright laws in your country.

## Distribution decision

No project licence was found in revision 93c6361. A public fork and an Android AAR do not establish permission to redistribute the application, artwork, fonts, native libraries or a modified desktop build. Confirm those rights with the rights holders before publication. The desktop project does not link the Android QuickJS or Nuvio binaries. Their corresponding source, build configuration and redistribution terms are absent. No content, manifest repositories, API keys, login credentials or test videos are packaged.

## Playback

The current adapter calls libmpv's public C API through JNA. It needs window IDs, per-file request headers, hardware decoding selection, delay controls and explicit player lifetime management. Direct access permits these controls and an independently replaceable library. No Mediamp benchmark or full feature comparison has been performed.

The Linux target uses the system libmpv.so.2 runtime ABI. The Windows loader requests libmpv-2.dll. Neither a codec pack nor a private FFmpeg build is included. Check the actual binary and all transitives for each architecture before bundling. Do not infer the licence from the OS or window system.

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

Ubuntu 22.04 normally has the older libmpv1 ABI. A compatible separately maintained runtime is required there. Debian 12 and newer and newer Ubuntu versions provide libmpv2. On Fedora check the distribution's mpv-libs and ffmpeg-free codec coverage. Users who require additional codecs can evaluate RPM Fusion where permitted. On Arch depend on mpv and check the runtime ABI after soname changes. Never replace the system's libraries automatically.

On Windows verify a reproducible mpv build with -Dgpl=false, the effective FFmpeg configure output, codec dependencies, CRT and licence texts before classifying a build as LGPL. Check for --enable-gpl, --enable-version3, --enable-nonfree and non-redistributable dependencies. A single build flag is insufficient. Preserve user replacement of dynamically linked libraries.

## Release evidence still required

Collect copyright notices, exact licence texts and any required corresponding-source offers for JBR, Kotlin, Compose, Skiko, JNA, Room, bundled SQLite, Bouncy Castle, OkHttp, application assets and all bundled native components under LICENSES/ in the distribution. Retain build recipes and sources for every copyleft binary. Verify the package contents match the bill of materials. The current branch is for development and testing.
