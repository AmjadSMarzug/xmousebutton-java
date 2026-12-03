# Built by the release workflow from the jpackage app image in dist/XMouseButton.
# Macros passed on the command line: version, release, appdir, srcdir.
%global __os_install_post %{nil}
%global debug_package %{nil}
%global _build_id_links none

Name:           xmousebutton
Version:        %{version}
Release:        %{release}
Summary:        Remap mouse buttons and the scroll wheel per application
License:        MIT
URL:            https://github.com/AmjadSMarzug/xmousebutton-java
BuildArch:      x86_64
AutoReqProv:    no
# The bundled Java runtime needs these system libraries.
Requires:       glibc
Requires:       alsa-lib
Requires:       libX11
Requires:       libXau
Requires:       libXext
Requires:       libXi
Requires:       libXrender

%description
XMouseButton remaps mouse buttons and the scroll wheel, with different
bindings for each application. This package includes its own Java runtime.

%install
mkdir -p %{buildroot}/opt
cp -a %{appdir} %{buildroot}/opt/xmousebutton
mkdir -p %{buildroot}/usr/bin
ln -s /opt/xmousebutton/bin/XMouseButton %{buildroot}/usr/bin/xmousebutton
mkdir -p %{buildroot}/usr/share/applications
install -m 0644 %{srcdir}/packaging/xmousebutton.desktop %{buildroot}/usr/share/applications/xmousebutton.desktop
install -m 0644 %{srcdir}/packaging/xmousebutton-start.desktop %{buildroot}/usr/share/applications/xmousebutton-start.desktop
mkdir -p %{buildroot}/usr/lib/udev/rules.d
install -m 0644 %{srcdir}/packaging/70-xmousebutton-uinput.rules %{buildroot}/usr/lib/udev/rules.d/70-xmousebutton-uinput.rules
mkdir -p %{buildroot}/usr/lib/modules-load.d
install -m 0644 %{srcdir}/packaging/xmousebutton-uinput.conf %{buildroot}/usr/lib/modules-load.d/xmousebutton-uinput.conf
mkdir -p %{buildroot}/usr/share/icons/hicolor/512x512/apps
install -m 0644 %{srcdir}/packaging/icons/xmousebutton.png %{buildroot}/usr/share/icons/hicolor/512x512/apps/xmousebutton.png
mkdir -p %{buildroot}/usr/share/licenses/%{name}
install -m 0644 %{srcdir}/LICENSE %{buildroot}/usr/share/licenses/%{name}/LICENSE

%post
modprobe uinput >/dev/null 2>&1 || :
udevadm control --reload-rules >/dev/null 2>&1 || :
udevadm trigger --name-match=uinput >/dev/null 2>&1 || :

%files
/opt/xmousebutton
/usr/bin/xmousebutton
/usr/share/applications/xmousebutton.desktop
/usr/share/applications/xmousebutton-start.desktop
/usr/lib/udev/rules.d/70-xmousebutton-uinput.rules
/usr/lib/modules-load.d/xmousebutton-uinput.conf
/usr/share/icons/hicolor/512x512/apps/xmousebutton.png
%license /usr/share/licenses/%{name}/LICENSE
