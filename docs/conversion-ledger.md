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

## Second checkpoint

* Ran `bash gradlew clean :app:assembleDebug :core:testDebugUnitTest :app:testDebugUnitTest :app:assembleRelease --max-workers=3 --continue` with Android SDK 36 and JBR 21. The command **failed** after 25m47s. Both APK tasks and 332 app tests passed. R8 emitted 127 Kotlin metadata warnings. The existing core test TraktAndDebridTest.testTraktAuthorizationUrlPkce requires a nonempty TRAKT_CLIENT_ID. With no local.properties the value defaults to empty. One of 247 tests failed. No compiler checks or assertions were removed.
* Ran `bash gradlew :core:testDebugUnitTest --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process -Dorg.gradle.jvmargs=-Xmx2048m` in an isolated copy with `TRAKT_CLIENT_ID=euthopiar-unit-test-only` in local.properties. Passed 247 tests in 5m25s. The test value was never added to APKs. Repeating the suite after the final shared client changes.
* Added Android and JVM ClientPlatform implementations around public service configuration, HTTP and logging. Shared existing Trakt, Simkl, Supabase and Debrid client sources. Kotlin 2.5 flagged a redundant non-null assertion in TraktClient and unused results at the desktop call sites. Used a scoped null check and validated the results.
* Ran `cd desktop && ./gradlew test createDistributable --max-workers=2` with EUTHOPIAR_JBR pointing at the verified JBR 25 SDK and EUTHOPIAR_TEST_VIDEO pointing at a synthetic MP4. All nine tests passed, including OAuth state, duplicate code, replay and 100 concurrent 401 responses. No live service credentials used.
* Ran `scripts/build-linux.sh` with Debian libmpv.so.2 on LD_LIBRARY_PATH. Linux amd64 .deb, .tar.gz, .tar.zst and SHA256SUMS.txt produced. All three checksums verified. JNA and SQLite native libraries were filtered for the target CPU and checked with readelf and ldd. Extracted using `dpkg-deb -x` and launched from usr/bin/euthopiar on an isolated Xvfb display. Encrypted settings and the saved title reloaded. A concurrent second launch reported instance_lock_busy. No system installation performed.
* Generated the local fixture with `python3 tests/stress/addon.py`. The UI installed it, rendered the catalog, saved the title, opened its details and played a generated 20-second MPEG-4 file. The fixture rejects missing custom headers and returned 200. libmpv logged software decoding. SQLite recorded 10250 ms and a dirty watchlist row. The active navigation and action text initially inherited white from the mobile theme. Explicitly used each button's content color.
* Closing the original in-process Linux player triggered X11 BadWindow on X_GetProperty. The same close without playback exited 0. Isolated Linux libmpv in a supervised process, enforced timeouts and moved control messages and credentials off argv. The first regression run exposed the inherited _JPACKAGE_LAUNCHER marker causing an unrecognized JVM option. A second run exposed native video initialization interfering with worker stdin. The final transport uses a Unix domain socket in a private directory, unlinked immediately after connection. Reproduction is in tests/stress/x11.py.
* `python3 tests/stress/x11.py --isolated-xvfb desktop/build/compose/binaries/main/app/Euthopiar/bin/Euthopiar` on Xvfb 1440x960x24 passed after these fixes. Observed `PASS playback, lock, progress, WAL and clean exit 5916`, software fallback, HTTP 200 on the protected video and exit code 0. The launcher test also runs against the extracted .deb in CI.

## CI and mobile regression diagnosis

* The first [GitHub Actions run](https://github.com/harshsinghalh/Euthopiar/actions/runs/50108792969) checked b362580. Ubuntu 24.04 x64 and ARM64 each built .deb, .rpm, .tar.gz and .tar.zst, passed SHA-256 validation, extracted the .deb and passed the isolated X11 playback test (5208 ms and 4875 ms respectively). GitHub stored the development packages as time-limited workflow artifacts. Neither runner installed them with the system package manager.
* Both Windows runners compiled test classes and produced the JBR application image. Windows did not execute media or Room tests. The Android provisioning action requested obsolete SDK package tools and stopped before compilation. Pinned the package list to platform-tools, platforms;android-36 and build-tools;34.0.0.
* Local `bash gradlew :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease --max-workers=3 --continue` built debug successfully and exposed AppLocaleManagerTest failures. The test worker reported an ExceptionInInitializerError in AppCacheManager.runAutomaticMaintenance accessing externalCacheDirs after Robolectric reset ActivityThread. See migration-inventory.md for the test-only isolation fix.
