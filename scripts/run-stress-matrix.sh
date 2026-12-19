#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export EUTHOPIAR_JBR="${EUTHOPIAR_JBR:-${JAVA_HOME:?Set JAVA_HOME to JBR SDK 25}}"
python3 tests/stress/generate_media.py
export EUTHOPIAR_TEST_VIDEO="$PWD/desktop/build/stress/native-test.mp4"
export EUTHOPIAR_TEST_SEGMENTS="$PWD/desktop/build/stress/adaptive"
EUTHOPIAR_DBUS_TEST=1 dbus-run-session -- desktop/gradlew -p desktop test --rerun createDistributable --max-workers=2
python3 tests/stress/schema.py
if [[ "${1:-}" == --android ]]; then
    bash gradlew clean :app:assembleDebug :app:testDebugUnitTest :core:testDebugUnitTest :app:assembleRelease --max-workers=2 --continue
fi
