#!/usr/bin/env bash
set -euo pipefail
blocked() { echo "BLOCKED_ENV $*" >&2; exit 2; }
case "${1:?Specify a distribution}" in
    fedora|rhel)
        [[ "$(getenforce)" == Enforcing ]] || blocked 'SELinux Enforcing host required'
        ;;
    ubuntu-22|ubuntu-24|debian-12|arch) ;;
    *) blocked "Unrecognized runner group" ;;
esac
[[ "$(uname -m)" =~ ^(x86_64|aarch64)$ ]] || blocked 'native x64 or arm64 required'
[[ -S "${XDG_RUNTIME_DIR:-}/${WAYLAND_DISPLAY:-wayland-0}" ]] || blocked 'Wayland compositor required'
[[ -n "${DISPLAY:-}" ]] || blocked 'XWayland display required for the embedded video window'
[[ -e /dev/dri/renderD128 || -e /dev/nvidia0 ]] || blocked 'accessible hardware decoder required'
python3 - <<'PYTHON' || blocked 'install libmpv ABI 2 or 1.109'
from ctypes import CDLL, c_ulong
from ctypes.util import find_library
name = find_library('mpv')
if not name:
    raise SystemExit('libmpv missing')
mpv = CDLL(name)
mpv.mpv_client_api_version.restype = c_ulong
major, minor = divmod(mpv.mpv_client_api_version(), 65536)
if major != 2 and (major != 1 or minor < 109):
    raise SystemExit('unsupported libmpv client version')
PYTHON
for language in en zh ar hi; do
    [[ -n "$(fc-list ":lang=$language" family)" ]] || blocked "missing $language font"
done
[[ -n "$(fc-list ':charset=1f600' family)" ]] || blocked 'missing emoji font'
wayland-info >/dev/null
xdpyinfo >/dev/null
ffmpeg -hide_banner -hwaccels
