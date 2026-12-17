Name: euthopiar
Version: 1.9.2
Release: 0.1.desktop.dev%{?dist}
Summary: Euthopiar desktop development build
License: LicenseRef-Euthopiar
URL: https://github.com/TheARCreactorGUY/Euthopiar
Requires: mpv-libs, gtk3, fontconfig, libsecret, libX11, libXext, libXi, libXrender, libXtst, alsa-lib, mesa-libGL, libwayland-client.so.0()(64bit), pipewire-libs
ExclusiveArch: x86_64 aarch64
%global debug_package %{nil}

%description
Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

%install
mkdir -p "%{buildroot}"
cp -a "%{staged}/opt" "%{staged}/usr" "%{buildroot}/"

%files
/opt/Euthopiar
%{_bindir}/euthopiar
%{_datadir}/applications/com.euthopiar.Desktop.desktop
%{_datadir}/metainfo/com.euthopiar.Desktop.metainfo.xml
%{_datadir}/icons/hicolor/1024x1024/apps/com.euthopiar.Desktop.png
