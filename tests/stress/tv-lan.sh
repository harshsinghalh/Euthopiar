#!/usr/bin/env bash
# Dedicated bridge without NAT or published ports. Docker --internal filters
# multicast to 224.0.0.251, which is outside the unicast bridge subnet.
set -euo pipefail
cd "$(dirname "$0")/../.."
java="$(realpath "${JAVA_HOME:?Set JAVA_HOME to JDK 21}")"
app="$(realpath "${1:-desktop/build/compose/binaries/main/app/Euthopiar}/lib/app")"
tests="$PWD/desktop/build/classes/kotlin/test"
test -f "$tests/com/euthopiar/desktop/TvLanProbeKt.class"
test -x "$java/bin/java"
test -d "$app"
network=$(docker network create -o com.docker.network.bridge.enable_ip_masquerade=false "euthopiar-tv-$$-$RANDOM")
server=""
cleanup() {
    if [[ -n "$server" ]]; then
        docker logs "$server"
        docker rm -f "$server" >/dev/null
    fi
    docker network rm "$network" >/dev/null
}
trap cleanup EXIT
args=(--network "$network" --user "$(id -u):$(id -g)" --cap-drop=ALL --security-opt=no-new-privileges --read-only --tmpfs /tmp:rw,exec,size=256m
      -v "$java:/jdk:ro" -v "$app:/app:ro" -v "$tests:/tests:ro" -e EUTHOPIAR_ISOLATED_NETWORK=1
      debian:12-slim /jdk/bin/java -Djava.awt.headless=true -Duser.home=/tmp --enable-native-access=ALL-UNNAMED
      -cp '/tests:/app/*' com.euthopiar.desktop.TvLanProbeKt)
server=$(docker run -d "${args[@]}" receive)
# The transient PIN travels only over stdin between test containers.
docker exec "$server" sh -ec '
    for i in $(seq 1 150); do
        if test -s /tmp/pair; then cat /tmp/pair; exit 0; fi
        sleep .2
    done
    exit 1
' | docker run --rm -i "${args[@]}" send
test "$(timeout 30 docker wait "$server")" = 0
