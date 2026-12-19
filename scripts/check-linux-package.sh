#!/usr/bin/env bash
# Test a package in a disposable container. Only the package set and test data are mounted.
set -euo pipefail
cd "$(dirname "$0")/.."
case "$(uname -m)" in
    x86_64) arch=amd64 ;;
    aarch64) arch=arm64 ;;
    *) echo 'BLOCKED_ENV Native x64 or ARM64 host required' >&2; exit 2 ;;
esac
case "${1:-}" in
    jammy) image=ubuntu:22.04 ;;
    debian) image=debian:12-slim ;;
    fedora) image=fedora:45 ;;
    arch) image=archlinux:base-devel ;;
    *) echo 'Usage: scripts/check-linux-package.sh debian|jammy|fedora|arch [package-directory]' >&2; exit 2 ;;
esac
dir="$(realpath "${2:-desktop/build/packages/$arch}")"
(cd "$dir" && sha256sum --check SHA256SUMS.txt)
args=(--rm -v "$dir:/pkg:ro" -v "$PWD/tests/stress:/stress:ro" -v "$PWD/packaging/linux:/source:ro")
if [[ "$1" == debian || "$1" == jammy ]]; then
    args+=(--shm-size=384m)
fi
if [[ -n "${EUTHOPIAR_CA_BUNDLE:-}" ]]; then
    args+=(-v "$(realpath "$EUTHOPIAR_CA_BUNDLE"):/tmp/extra-ca.pem:ro" -e http_proxy -e https_proxy)
fi
docker run "${args[@]}" "$image" bash /stress/linux-install.sh "$1"
