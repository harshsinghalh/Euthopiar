# Euthopiar Desktop development builds

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

These unsigned builds are for testing with a separate profile. They do not implement every Android feature. Review the [conversion ledger](conversion-ledger.md) for test results, [migration inventory](migration-inventory.md) for source ownership and [codec audit](licensing-and-codecs.md) before distributing binaries.

## Try a build

Maintainers can find the [desktop packages for 5d4acbb](https://github.com/harshsinghalh/Euthopiar/releases/tag/untagged-95a73b96cdcbc1edd532) and [Android regression APKs for e709a60](https://github.com/harshsinghalh/Euthopiar/releases/tag/untagged-ea9a6dd6de620e8fdb06) in unpublished GitHub drafts. Both Android APKs use development signatures. Use a separate test device. Installing over an upstream build may fail because of a signing key mismatch. Keep your existing installation and data.

Use a package from the [desktop workflow](https://github.com/harshsinghalh/Euthopiar/actions/workflows/desktop-release.yml?query=branch%3Adesktop-conversion). Download the artifact named `Euthopiar-development-<runner>` for your CPU. The checks artifacts contain reports. GitHub retains package artifacts for 14 days. An unpublished draft on the fork is visible only to maintainers. A package built on Ubuntu does not establish compatibility with every Debian, RPM or Arch system.

| Host | Archive or installer | Media runtime |
|---|---|---|
| Ubuntu 22.04, Ubuntu 24.04 or Debian 12+, x64 or ARM64 | Extract the portable tarball and run `Euthopiar/bin/Euthopiar`, or install the matching deb using apt | System libmpv ABI 2 or Ubuntu 22.04 libmpv1 0.34.1, GTK 3, fontconfig, X11 or XWayland and an audio server. Install libsecret-tools to use Secret Service. |
| Fedora or Arch | RPM, AppImage or portable tarball for evaluation | A matching mpv-libs or mpv package providing libmpv.so.2. Fedora 45 and Arch x64 container installation checks passed. SELinux and physical desktop tests are pending. |
| Windows | Per-user MSI, EXE or extracted portable ZIP | Supply a trusted libmpv-2.dll and its dependencies with the same architecture as the app. Set EUTHOPIAR_MPV_DIR to that absolute folder, or keep the DLL beside the portable executable. |

Use the checksum file that accompanies the exact download. On Linux run `sha256sum -c SHA256SUMS.txt` from the directory containing the full package set. On Windows compare `Get-FileHash -Algorithm SHA256 -LiteralPath .\package.msi` with the named entry. Verify individual downloads by matching the exact file name and hash. A hash checks integrity. Development binaries carry no publisher signature.

For a local runtime check use `Euthopiar/bin/Euthopiar --check-runtime` from the Linux extraction directory. On Windows use `(Start-Process .\Euthopiar.exe -ArgumentList '--check-runtime' -PassThru -Wait).ExitCode` in the app folder. A successful check returns zero after loading SQLite and initializing libmpv. It does not access a profile or exercise a display driver. These builds do not bundle an external player or codec pack.

On Linux the application tries libmpv.so.2 first. It can load libmpv.so.1 on Ubuntu 22.04 and checks for client API 1.109 or later. Never create a compatibility symlink. Ubuntu 22.04 and Debian 12 ARM64 still require testing. Avoid portable mode in a read-only AppImage mount.

Linux video uses an X11 surface embedded in the application window. Keep XWayland available in a Wayland session. When GPU initialization fails, the player can use software X11 output. The desktop log records the decoder and output driver.

The Linux worker includes an outline Noto Emoji fallback for subtitles. It uses the system Fontconfig configuration and adds its own font directory for playback only. The interface can continue to use color emoji. If you set FONTCONFIG_FILE or FONTCONFIG_PATH yourself, the worker preserves those settings. Include an outline emoji font in your own configuration if subtitle glyphs are missing.

For offline titles, install the language fonts you need. On Debian or Ubuntu the recommended packages are `fonts-noto-core`, `fonts-noto-cjk` and `fonts-noto-color-emoji`. The [font check](font-verification.md) lists the tested samples.

### Windows playback for a development build

Use a runtime you trust. To reproduce the hosted tests, choose the archive that matches **the installed app's architecture**. These downloads come directly from the third-party mpv-winbuild project. The Windows packages contain no libmpv DLL.

| Package | Archive used by CI | SHA-256 of libmpv-2.dll |
|---|---|---|
| x64 | [x86_64 mpv development archive](https://github.com/zhongfly/mpv-winbuild/releases/download/2026-12-17-af46702b05/mpv-dev-lgpl-x86_64-20261217-git-af46702b05.7z) | `47e91ba3beb236414e1567e6c87d4f99b664ec1de9823f837fbdf90e197df0dc` |
| ARM64 | [aarch64 mpv development archive](https://github.com/zhongfly/mpv-winbuild/releases/download/2026-12-17-af46702b05/mpv-dev-lgpl-aarch64-20261217-git-af46702b05.7z) | `201593cdfd0934d81e6e31269990fd3233c75c640f9a28319e6b690ee2a70b59` |

1. Compare the archive hash with the [Windows build inventory](licensing-and-codecs.md#windows-native-test-inventory) using `Get-FileHash -Algorithm SHA256 -LiteralPath .\archive.7z` with the downloaded filename.
2. Extract only `libmpv-2.dll` into an empty per-user folder. Verify its hash against the table before using it. If either hash differs, discard that download.
3. Set the user variable `EUTHOPIAR_MPV_DIR` to the absolute path of that folder. With a portable installation you can place the verified DLL beside the executable. Open a fresh terminal in the application folder and check the media and database libraries without opening a profile.

```powershell
$probe = Start-Process -FilePath .\Euthopiar.exe -ArgumentList '--check-runtime' -Wait -PassThru
$probe.ExitCode
```

Exit 0 confirms initialization. Exit 2 indicates a library load failure and exit 3 an initialization failure. Check the architecture and path before trying again. The two pinned DLLs also require a matching Vulkan loader, even for software decoding. If it is missing, use the graphics vendor’s driver or a supported Vulkan runtime. Avoid downloading individual system DLLs. Remove the user variable and the external runtime folder when you stop using them.

## First use

1. Unlock the system vault. Without Secret Service on Linux, choose a passphrase of at least 12 characters. Losing the passphrase or the account key can make settings and playlists unrecoverable.
2. In Settings, enter the HTTPS manifest address of a trusted Stremio addon. No sources are bundled. HTTP loopback is supported for local tests.
3. Open a title from Home or Search. Use Watchlist or Playlists to save it. For series, select a season and use Save episode. Library shows saved lists, playback progress and downloads.
4. Select a direct source for internal playback. For a supported direct file, Download writes to permanent storage. Completed files are available from Library when the addon is offline. Open in launches a detected player or a trusted path set in Settings. URLs and headers sent to another player may be visible in the local process list. Use the internal player for private links.
5. The optional update check looks for newer stable desktop packages on the upstream GitHub project. It filters by CPU and OS. Verify file compares a local download against the published asset digest. The checker never installs or executes a file.

## Profiles and family viewing

Existing installations keep their library under **Primary**. This is the Master profile. **Cinema** starts as a separate Standard profile. Open the avatar menu and choose **Manage profiles** to change a name, choose one of the eight Android avatars, create a profile, set a PIN or remove a profile. Roles are fixed at creation. Choose **Lock and switch profile** before handing the computer to someone else.

To add a Kids profile, first edit Primary and save a four-digit PIN. While any Kids profile exists, each adult or Guest profile requires its own PIN or, if it has none, the Master PIN. The Master PIN stays required on restart. Five incorrect attempts trigger a 30-second lockout that survives restarting the application. The app stores PIN verifiers inside the credential vault. Use separate operating system accounts if other users must be unable to access your files.

Kids sees only titles with an explicit G, PG, U, TV-Y, TV-Y7, TV-Y7-FV, TV-G, 0, 0+, 6 or 6+ rating. Live TV, addons marked adult, adult genres and horror are excluded. Conflicting detail metadata blocks the title in that profile. The filter depends on accurate third-party metadata. A catalog missing age ratings can appear empty. Check your providers before sharing a Kids profile.

Profiles have separate watchlists, histories, playlists, downloads and caches. Standard profiles initially inherit the Master's addon addresses and card scale. Kids and Guest use the Master's current addon list. Only share trusted addons since their addresses can contain account credentials. Kids and Guest have no Settings, linked trackers or external player controls. Guest sessions do not save playback history or allow library changes.

Secondary profiles store files under `profiles/<id>` in the corresponding data, configuration and cache locations. Deleting a profile permanently removes its settings and playlist key. Local files including offline downloads remain on disk. Back up what you need first. Desktop profiles do not currently sync to mobile.

## Keyboard shortcuts

| Keys | Action |
|---|---|
| Ctrl+K, Ctrl+F, or / from Home | Search |
| Space, Left or Right | Pause or resume, seek |
| Up or Down, M | Volume, mute |
| F, Esc | Toggle fullscreen, exit or go back |
| S, A | Cycle subtitle or audio tracks |
| Ctrl+S during playback | Open or close caption styling |
| [ and ] | Change playback speed |
| Comma and period | Adjust audio delay |
| Minus and equals | Adjust subtitle delay |

## Caption styling

Choose **Style** or press **Ctrl+S** while playing. Use **S** to cycle tracks. Pick one of the five presets or change text size, color, typeface, weight, edge, background, opacity, position, alignment and offset. Selecting a preset preserves placement. The player applies changes immediately to text captions. Select **Save style** to keep these preferences in your encrypted profile. Guest and Kids can apply changes for the current video only.

Choose **Original** and save to restore the video's authored styling. Cancel or press Escape to discard an unsaved change. Original is the default. The preview uses Android's Compose caption renderer. Video uses libass, so installed fonts, background edges and effects can differ. Preset animations appear only in the preview. Image-based subtitles have their own appearance.

## System media controls

Linux exposes MPRIS on the session bus. Windows uses System Media Transport Controls for the playback window. During playback the OS can show the title, episode title, play state, speed and timeline. Other software in the same login session and the lock screen may display this information. The app sends no stream address, headers, account identifier or artwork URL to the system controls.

Use the system controls or media keys to play, pause or stop. Previous and Next apply to adjacent episodes in the current selection. Rewind and fast-forward seek by ten seconds on seekable video. The OS chooses which buttons to display. A controller can also request a position within a seekable video or a speed from 0.25× to 4×.

If Windows media services are unavailable, the player still accepts keyboard controls and requests that the system stay awake during playback. The log records `smtc_unavailable` with the failing operation and HRESULT when available. To check for a missing or mismatched bridge, use `--check-runtime`. The Windows preflight checks that `app/euthopiar_smtc.dll` loads and reports the expected interface version. Testing the actual controls requires a Windows session with the media service running.

## Data and privacy

Linux uses `euthopiar` under XDG_CONFIG_HOME, XDG_DATA_HOME and XDG_CACHE_HOME. Windows uses `%APPDATA%\Euthopiar` for configuration and `%LOCALAPPDATA%\Euthopiar` for data and cache. Pass `--portable` or use the EuthopiarData directory adjacent to the launcher. Portable paths do not make DPAPI or keyring credentials portable across accounts.

Keep the data and configuration directories together when backing up a closed profile. Room stores viewing history and the watchlist in a local SQLite database. User playlists use a separate AES-GCM file with a random key protected by the settings vault. Downloads are regular local media files. Cache clearing excludes the download root. Never point a development build at live Android app data.

Browser OAuth uses a temporary loopback listener.

## Smart cache

Open Settings to see the size of images, HTTP data, playback buffers and P2P files. Choose 250 MB, 500 MB, 1 GB or 2 GB and a retention period of 3, 7, 14 or 30 days. Changes trigger cleanup. Use **Clean up now** to run it again or clear an individual category. The app removes abandoned temporary files and stale updates first. It keeps images for at least 14 days unless size or storage limits require earlier eviction. Below 512 MB free, it reduces the budget and stops new cache writes. Saved and in-progress downloads have a separate directory.

An unlocked profile can reuse encrypted home catalog and detail responses when the provider explicitly allows public caching. Search, account requests and stream lists always go to the provider. The same profile key protects cached video blocks. Artwork remains ordinary image data. A provider can expire cached content before your retention period ends.

For progressive MP4, MKV and WebM, the player checks for byte ranges, a stable file identifier and an explicit public lifetime. An eligible file plays through a temporary loopback address. Each block is checked against the same identifier before reuse. If a server sends inconsistent ranges, the player retries the original URL directly. Adaptive HLS and DASH, local downloads and requests with cookies or HTTP authorization use the native player directly. Cached blocks do not make a title available offline. Use Downloads for that.

## TV Companion

Use a trusted private IPv4 network. The Android TV protocol uses unencrypted HTTP and WebSockets. A device on the network could read commands, pairing tokens, stream headers or shared keys. Keep TCP 47831, UDP 5353 (mDNS), UDP 47832 (discovery fallback) and UDP 1900 (DLNA) off the public Internet. On Windows allow the app only on a private network. On Linux restrict any firewall exception to the intended local subnet and interface.

* Open the TV icon next to Euthopiar and choose **Remote**. Use **Find a TV on the network** and select the adapter, or type the TV's private IPv4 address. Use its six-digit PIN. A pairing link or a saved pairing QR image fills both fields. Delete QR captures after use.
* The D-pad, touchpad, playback buttons and keyboard act on the paired device. **Disconnect** keeps the encrypted pairing without automatic reconnection. **Forget TV** removes it locally. Revoke the controller on the receiver to invalidate the token.
* **Play on TV** from Details lets the TV find a stream. Sending an individual source or selecting **Continue on TV** in the player can share a direct URL, its headers and a subtitle. A desktop-only URL is removed so the TV can resolve the title with its own addons. Acceptance confirms delivery. Check playback on the TV.
* In **Share setup**, the Master chooses whether to include addon and repository addresses. Selecting a Debrid provider sends **all stored Debrid keys** with the selected provider marked active. These choices start off. Desktop saves repository addresses for sharing. Executing Nuvio JavaScript on desktop is still pending.
* To control this desktop from a phone, the Master opens **Receive**, selects a private adapter and starts the receiver. Show the phone the QR or PIN and close the panel for remote control. PINs expire after five minutes and rotate on success. Remote typing targets Search. An incoming handoff stays in the current unlocked profile. Allow setup import explicitly for each transfer. Stop the receiver to close the listener and discovery services. Starting the desktop app alone never opens the receiver.

The automated tests use loopback peers and two Linux containers on a dedicated bridge. Interoperability with a physical TV and discovery on a home network still need verification.

## Casting to a DLNA renderer

From a Master or Standard profile open **Details**, then choose **Cast** on a direct stream. Select the private network that connects this computer and the TV. **Find TVs** sends two SSDP requests on that interface. Select a renderer by name and address only if you trust it. DLNA shares the complete link and title with the device, usually over unencrypted HTTP. This can expose tokens embedded in stream URLs. Device names are self-reported. The app cannot verify the identity of a TV.

The playback bar offers Pause, Resume and Stop casting. End a cast before starting another. Closing the session attempts to stop the renderer. If the TV stops responding, use its own remote. An acknowledgement means the TV accepted the command. Playback of the selected container, codec, HLS or DASH manifest depends on the device. The app does not transcode or relay streams. Offline files, loopback links, torrents and sources that need additional HTTP headers are ineligible.

Discovery uses IPv4 on a selected multicast interface. Only same-subnet answers with an explicit device address and a matching control host are eligible. Point-to-point, loopback and link-local interfaces are excluded. For a missing device, check Wi-Fi client isolation, the selected network and VPN routes. On a trusted private profile, Windows Defender Firewall or firewalld must allow outgoing UDP to `239.255.255.250:1900`, replies to the application's ephemeral port and outgoing HTTP to the device's advertised ports. No permanent SSDP listener or public firewall change is required.

## Build from source

The desktop Gradle build imports source files and the version catalog from the Android checkout. Run from the repository root. Use JDK 21 for Gradle, JBR SDK 25 for packaging, Python 3.11+, FFmpeg for generated fixtures and a matching system media runtime. The desktop build uses Kotlin 2.5.0, Compose 1.13.0 and Room 2.8.5. Android retains its own Gradle wrapper, Kotlin, AGP and Room versions.

On Linux, install the dependencies above plus D-Bus, GLib tools, Python, binutils, xdotool, Xvfb, xauth and standard tar, gzip and zstd tools. For all five package formats include dpkg-deb, rpmbuild, curl and the mpv CLI. The helper downloads pinned AppImage tools and verifies their hashes.

```bash
export EUTHOPIAR_JBR=/absolute/path/to/jbrsdk-25
desktop/gradlew -p desktop run
EUTHOPIAR_EXTERNAL_MPV=1 RPM=1 APPIMAGE=1 xvfb-run -a -s '-screen 0 1440x960x24 -nolisten tcp' scripts/build-linux.sh
EUTHOPIAR_DBUS_TEST=1 dbus-run-session -- xvfb-run -a -s '-screen 0 1440x960x24 -nolisten tcp' python3 tests/stress/x11.py --isolated-xvfb desktop/build/compose/binaries/main/app/Euthopiar/bin/Euthopiar --offline
```

Windows development builds require PowerShell 7.3+, matching JBR SDK, WiX 3.14.1, CMake 3.21+, Visual Studio native tools including dumpbin, a current Windows SDK with C++/WinRT, Python and FFmpeg. Use the native x64 or ARM64 C++ toolchain for the system media bridge. ARM64 also builds the SQLite JNI library. The Windows tests use an interactive desktop session and the Windows media service.

```powershell
$env:EUTHOPIAR_JBR = 'C:\Tools\jbrsdk-25'
$env:EUTHOPIAR_MPV_DIR = 'C:\Tools\mpv-runtime'
.\scripts\build-windows.ps1 -Development -RuntimeDirectory $env:EUTHOPIAR_MPV_DIR
```

Linux outputs are below `desktop/build/packages`. Windows uses `desktop/build/<build-id>/packages`. The signed Windows packaging path requires a reviewed runtime, notices and a signing identity. The WinGet generator requires an already published, validly signed MSI. The Flatpak builder requires a reviewed codec tree and matching runtime. Neither path has release clearance.

The stress scripts require FFmpeg and Python for generating local media. Hosted Windows runners receive disposable HLS and DASH streams from the fixture job. Test streams stay outside the installer. Use the following command on an isolated Linux display to check three launches of an extracted DEB, including a recovery from corrupted cache files. Replace the path with the extracted launcher's location.

```sh
xvfb-run -a -s '-screen 0 1440x960x24 -nolisten tcp' python3 tests/stress/cache_restart.py --isolated-xvfb ./installed/usr/bin/euthopiar
```

Linux packages install the native JNA dispatcher in lib/app. The launcher and video worker can load it even when the profile's cache is mounted noexec. The Debian and Ubuntu installation tests exercise offline and low-storage playback on separate profiles. The latter uses a 384 MiB non-executable tmpfs and verifies that eviction preserves both download markers.

On a Docker host, run `scripts/check-linux-package.sh jammy` or substitute `debian`, `fedora` or `arch`. The script checks the local SHA-256 manifest before mounting a package directory and the test fixtures read-only into a temporary container. Pass a second argument for a different package directory. For systems using a private HTTPS proxy, set `EUTHOPIAR_CA_BUNDLE` to a trusted PEM bundle. The Debian and Ubuntu tests include an isolated Xvfb display and a private D-Bus session for offline playback as a non-root user. Fedora and Arch check installation, native library initialization and removal.

The development scripts call `createDistributable`. The Gradle release build configures AOT prebuild separately. There are no cold-start benchmark results for these packages.

The Android wrapper still builds from the repository root. The GitHub workflow supplies the non-secret Trakt client ID fixture only for the core URL tests and removes it before assembling app binaries. Never overwrite a developer's local.properties with test data.

## Staging Android regression builds

When a commit with the `[desktop-draft] ` prefix changes the Android build inputs, CI also creates a separate unpublished Android test draft for that exact revision. Desktop-only follow-ups keep the earlier Android reference. No signing keys are stored in the repository.

The Android job checks the signatures, rejects a leaked test ID and uploads the two build variants and their checksums to the workflow. To stage the pair on the fork, prepare an empty draft marked as a prerelease with tag `android-check-<first seven characters of the mobile revision>` targeting the full source commit. The mobile revision comes from `git log -1 --format=%H -- app core gradle gradle.properties gradlew build.gradle.kts settings.gradle.kts`. A push to `desktop-conversion` whose subject starts with `[android-draft] ` runs the upload after the Android job passes. The job rejects a public release, a mismatched target or a nonempty draft. This path never publishes a release.

## Retrying failed uploads

If the checked installers already exist as Actions artifacts but the staging job failed to create a release, the maintainer can prepare an **empty draft prerelease** on the fork. Use the complete tested commit SHA as its target. Android uses the tag above. Desktop uses `desktop-dev-<desktop workflow run ID>`. Include the disclaimer and mark the draft as a development build.

A push on the desktop-conversion branch with subject `[stage-verified] <Android run ID> <desktop run ID>` retries the transfer. Use a single hyphen in either position to leave that platform alone. Both IDs come from the original desktop-release.yml workflow. The job checks repository, branch, commit ancestry, source jobs, failed staging job, draft state, package names and SHA-256 manifests before uploading. A missing artifact, partial upload, different source commit or published release stops this path. It never overwrites or publishes assets.
