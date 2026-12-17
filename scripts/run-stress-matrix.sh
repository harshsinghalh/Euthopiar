#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export EUTHOPIAR_JBR="${EUTHOPIAR_JBR:-${JAVA_HOME:?Set JAVA_HOME to JBR SDK 25}}"
mkdir -p desktop/build/stress
export EUTHOPIAR_TEST_VIDEO="$PWD/desktop/build/stress/native-test.mp4"
ffmpeg -nostdin -y -v error -f lavfi -i testsrc2=duration=5:size=320x180:rate=24 -c:v mpeg4 -movflags +faststart "$EUTHOPIAR_TEST_VIDEO"
EUTHOPIAR_DBUS_TEST=1 dbus-run-session -- desktop/gradlew -p desktop test createDistributable --max-workers=2
python3 tests/stress/schema.py
if [[ "${1:-}" == --android ]]; then
    bash gradlew clean :app:assembleDebug :app:testDebugUnitTest :core:testDebugUnitTest :app:assembleRelease --max-workers=2 --continue
fi
