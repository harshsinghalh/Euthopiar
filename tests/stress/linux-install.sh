#!/usr/bin/env bash
# Invoked only by scripts/check-linux-package.sh in a disposable test container.
set -euo pipefail
test -f /.dockerenv && test -d /pkg && test -d /source || exit 2
case "${1:?}" in
    debian|jammy)
        export DEBIAN_FRONTEND=noninteractive
        if [[ -s /tmp/extra-ca.pem ]]; then
            mkdir -p /etc/ssl/certs
            cp /tmp/extra-ca.pem /etc/ssl/certs/ca-certificates.crt
            if [[ $1 == jammy ]]; then
                sed -i 's,http://,https://,g' /etc/apt/sources.list
            else
                sed -i 's,http://deb.debian.org,https://deb.debian.org,g' /etc/apt/sources.list.d/debian.sources
            fi
        fi
        apt-get -o APT::Update::Error-Mode=any update
        apt-get install --no-install-recommends -y /pkg/*.deb libgl1-mesa-dri xvfb xauth xdotool dbus-daemon libglib2.0-bin python3 ffmpeg fonts-dejavu-core
        if [[ $1 == jammy ]]; then runtime=libmpv1; else runtime=libmpv2; fi
        dpkg-query -W euthopiar "$runtime" libc6
        /usr/bin/euthopiar --check-runtime
        useradd -m qa
        runuser -u qa -- env EUTHOPIAR_DBUS_TEST=1 dbus-run-session -- xvfb-run -a \
            -s '-screen 0 1440x960x24 -nolisten tcp' python3 /stress/x11.py --isolated-xvfb /usr/bin/euthopiar --offline
        # The 384 MiB volume is both smaller than the reserve and mounted noexec.
        grep -E ' /dev/shm tmpfs [^ ]*noexec' /proc/mounts
        runuser -u qa -- env EUTHOPIAR_DBUS_TEST=1 dbus-run-session -- xvfb-run -a \
            -s '-screen 0 1440x960x24 -nolisten tcp' python3 /stress/x11.py --isolated-xvfb /usr/bin/euthopiar --low-storage
        apt-get remove -y euthopiar
        ;;
    fedora)
        options=(--setopt=install_weak_deps=False)
        if [[ -s /tmp/extra-ca.pem ]]; then options+=(--setopt=sslcacert=/tmp/extra-ca.pem); fi
        dnf "${options[@]}" -y install /pkg/*.rpm
        rpm -V euthopiar
        rpm -q glibc mpv-libs euthopiar
        /usr/bin/euthopiar --check-runtime
        rpm -e euthopiar
        ;;
    arch)
        if [[ -s /tmp/extra-ca.pem ]]; then cp /tmp/extra-ca.pem /etc/ssl/certs/ca-certificates.crt; fi
        useradd -m qa
        cd /home/qa
        cp /source/PKGBUILD /source/com.euthopiar.Desktop.{desktop,metainfo.xml} /pkg/*.tar.zst /pkg/SHA256SUMS.txt .
        chown qa:users ./*
        pacman -Syu --noconfirm --needed mpv fontconfig gtk3 libsecret libglvnd alsa-lib wayland \
            libx11 libxext libxi libxrender libxtst libpipewire
        runuser -u qa -- makepkg --noconfirm
        pacman -U --noconfirm ./*.pkg.tar.zst
        pacman -Q euthopiar-desktop-bin glibc mpv
        runuser -u qa -- /usr/bin/euthopiar --check-runtime
        pacman -R --noconfirm euthopiar-desktop-bin
        ;;
    *) exit 2 ;;
esac
test ! -e /usr/bin/euthopiar
test ! -e /opt/Euthopiar/bin/Euthopiar
echo "PASS $1 installation, runtime and uninstall"
