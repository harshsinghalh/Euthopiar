#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export EUTHOPIAR_JBR="${EUTHOPIAR_JBR:-${JAVA_HOME:?Set JAVA_HOME to JBR SDK 25}}"
mkdir -p desktop/build/stress
export EUTHOPIAR_TEST_VIDEO="$PWD/desktop/build/stress/native-test.mp4"
ffmpeg -nostdin -y -v error -f lavfi -i testsrc2=duration=5:size=320x180:rate=24 -c:v mpeg4 -movflags +faststart "$EUTHOPIAR_TEST_VIDEO"
export EUTHOPIAR_TEST_SEGMENTS="$PWD/desktop/build/stress/adaptive"
mkdir -p "$EUTHOPIAR_TEST_SEGMENTS"
ffmpeg -nostdin -y -v error -i "$EUTHOPIAR_TEST_VIDEO" -c:v mpeg2video -g 12 -f hls -hls_time 1 -hls_list_size 0 "$EUTHOPIAR_TEST_SEGMENTS/stream.m3u8"
ffmpeg -nostdin -y -v error -i "$EUTHOPIAR_TEST_VIDEO" -c:v copy -f dash -seg_duration 1 "$EUTHOPIAR_TEST_SEGMENTS/stream.mpd"
EUTHOPIAR_DBUS_TEST=1 dbus-run-session -- desktop/gradlew -p desktop test createDistributable --max-workers=2
python3 tests/stress/schema.py
if [[ "${1:-}" == --android ]]; then
    bash gradlew clean :app:assembleDebug :app:testDebugUnitTest :core:testDebugUnitTest :app:assembleRelease --max-workers=2 --continue
fi
