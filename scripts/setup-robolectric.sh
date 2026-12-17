#!/usr/bin/env bash
# Fetch the three Android runtimes used by the existing Robolectric tests before
# Gradle starts the parallel workers. Never replace a mismatched local artifact.
set -euo pipefail
pins=$(realpath "$(dirname "$0")/robolectric.sha256")
root="${1:-$HOME/.m2/repository/org/robolectric/android-all-instrumented}"
mkdir -p "$root"
cd "$root"
while read -r digest filename; do
    [[ $digest =~ ^[0-9a-f]{64}$ ]]
    [[ $filename =~ ^[0-9]+-robolectric-[0-9]+-i[0-9]+/android-all-instrumented-[0-9]+-robolectric-[0-9]+-i[0-9]+\.(jar|pom)$ ]]
    if [[ ! -f $filename ]]; then
        mkdir -p "$(dirname "$filename")"
        partial=$(mktemp "$filename.part.XXXXXX")
        for repo in https://repo.maven.apache.org/maven2 https://maven-central.storage-download.googleapis.com/maven2; do
            if curl --fail --silent --show-error --location --proto '=https' --retry 3 --retry-max-time 60 \
                --connect-timeout 12 --max-time 180 "$repo/org/robolectric/android-all-instrumented/$filename" -o "$partial"; then
                break
            fi
            echo "Robolectric download failed at $repo" >&2
        done
        printf '%s  %s\n' "$digest" "$partial" | sha256sum --check -
        mv "$partial" "$filename"
        sha512sum "$filename" | cut -d' ' -f1 > "$filename.sha512"
    fi
done < "$pins"
sha256sum --check "$pins"
