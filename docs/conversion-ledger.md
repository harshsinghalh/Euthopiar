# Desktop conversion ledger

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

Source baseline 93c6361 on main. Work is on desktop-conversion in the connected fork. Distribution is pending parity, release testing and redistribution clearance.

| Area | State | Evidence or next check |
|---|---|---|
| Source and import audit | VERIFIED | git ls-files and inspection of 577 files in migration-inventory.md |
| Android regression gate | IN_PROGRESS | Debug, unit tests and minified release |
| JVM source sharing, Room, addon transport and UI | IN_PROGRESS | Desktop build isolated from Android |
| QuickJS and native torrent | BLOCKED | Android binaries only. Desktop worker implementations and sandbox tests outstanding |
| Supabase playlist RPC | BLOCKED | No signature in checkout. Current Android client uses a table upsert |
| Packaging and distribution | BLOCKED | See licensing-and-codecs.md |

## Initial build diagnostics

Ran `bash gradlew clean :app:assembleDebug :core:testDebugUnitTest :app:testDebugUnitTest :app:assembleRelease`. Wrapper download failed with ConnectException until the JVM inherited the environment's HTTPS proxy. The system JVM then reported missing JAVA_COMPILER. Verified JBR SDK archives against JetBrains SHA-512 and reran with JBR SDK 21.0.13.1. SDK location was missing. Installed Android platform 36 revision 2, build tools 34.0.0 and platform tools 37.0.4 under the workspace after verifying repository metadata checksums.

## First desktop build

* Built the desktop wrapper with `gradle wrapper --gradle-version 9.5.1 --gradle-distribution-sha256-sum bafc141b619ad6350fd975fc903156dd5c151998cc8b058e8c1044ab5f7b031f --no-validate-url`. Enabled URL validation in the committed properties. `cd desktop && ./gradlew tasks --max-workers=3` succeeded.
* `./gradlew test --continue --max-workers=3` initially reported unresolved networking dependencies and KSP MissingType. Declared OkHttp and coroutines directly and isolated the DAO and entity physical source directory for KSP. All eight subprojects compiled on the next build. A concurrent edit to MediaEngine required rebuilding core-model. The next build succeeded with NO-SOURCE for tests before adding the stress suite.
* `EUTHOPIAR_TEST_VIDEO=/workspace/work/test.mp4 ./gradlew test --max-workers=2` ran seven tests. Six passed and the native test exposed JNA looking for the development libmpv.so symlink. Changed the Linux lookup to the runtime soname libmpv.so.2. The next compile caught deprecated Compose password and SwingPanel APIs under -Werror. Migrated to OutlinedSecureTextField and background on the AWT component.
* `./gradlew test createDistributable --max-workers=2 --continue` with the same video and Debian libmpv2 on LD_LIBRARY_PATH passed seven tests including three native playback sessions with null audio and video outputs. Packaging stopped at checkRuntime because AotPrebuild requires Java 25. Added EUTHOPIAR_JBR for the packaging toolchain.
* Desktop Room 2.8.5 with bundled SQLite 2.7.1 exported 05d95d5ec411e58942b2891295424783, matching Android Room 2.6.1 v8. Both mobile v7 and v8 schema tests passed, including an exact dirty-row acknowledgement and reopen. The JSON serializer omits false and empty default properties. No destructive fallback.
* The shared parser code now delegates to StreamTransport. The desktop network stack does not use the existing Android trust-all client. Android retains its playback adapter. Split CardScaleMode, ProfileType, Android font loading and SmartCachePolicy into files in their original packages.
* `EUTHOPIAR_JBR=/workspace/work/jbr25 ./gradlew test createDistributable --max-workers=2` succeeded in 47s. The resulting Linux x64 development image embeds Java 25.0.5.1. The test task was up to date. This is a development image, with no release approval.
