{ pkgs ? import <nixpkgs> {} }:

let
  # Collect all the runtime libraries that Skiko, the JDK, and MPV need
  runtimeLibs = with pkgs; [
    stdenv.cc.cc.lib
    libGL
    glib
    libx11
    libxext
    libxrender
    libxtst
    libxi
    fontconfig
    dbus

    # MPV and its common dependencies
    mpv
    ffmpeg
    libass
    libplacebo
    libcdio
    pkgs."libcdio-paranoia"
    libdvdnav
    mujs
    lcms2
    libarchive
    libbluray
    lua5_1
    rubberband
    SDL2
    libuchardet
    zimg
    pkgs."alsa-lib"
    jack2
    openal
    pipewire
    libpulseaudio
    libcaca
    libdrm
    pkgs."libdisplay-info"
    mesa
    libjpeg
    wayland
    libxkbcommon
    libxscrnsaver
    libxrandr
    libxv
    libvdpau
    libva

    # GTK for Wayland support lib
    gtk3
    pango
    cairo
    atk
    pkgs."gdk-pixbuf"
    harfbuzz

    fuse
    zlib
    binutils
  ];
in
pkgs.mkShell {
  nativeBuildInputs = with pkgs; [
    openjdk21
    gradle
    pkgs."pkg-config"
    wget
    file
    squashfsTools
    appimage-run
    desktop-file-utils
    shared-mime-info
  ];

  buildInputs = runtimeLibs;

  shellHook = ''
    # Export the dynamic paths straight into the terminal session
    export LD_LIBRARY_PATH="${pkgs.lib.makeLibraryPath runtimeLibs}"

    # Optional: Automatically set your Java home directory for Gradle tasks
    export JAVA_HOME="${pkgs.openjdk21.home}"

    # Required for some AppImage tools
    export XDG_DATA_DIRS="${pkgs.gsettings-desktop-schemas}/share/gsettings-schemas/${pkgs.gsettings-desktop-schemas.name}:${pkgs.gtk3}/share/gsettings-schemas/${pkgs.gtk3.name}:$XDG_DATA_DIRS"

    # Help MPV find its audio backends
    export ALSA_PLUGIN_DIRS="${pkgs.alsa-plugins}/lib/alsa-lib"
  '';
}
