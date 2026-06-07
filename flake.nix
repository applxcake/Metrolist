{
  description = "Metrolist NixOS Package";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
  };

  outputs = { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs { system = system; };

      nativeDeps = with pkgs; [
        xorg.libX11
        xorg.libXext
        xorg.libXrender
        xorg.libXtst
        libxi
        libGL
        glib
        fontconfig
        freetype
        dbus
        mpv
      ];
    in
    {
      packages.${system}.default = pkgs.stdenv.mkDerivation {
        pname = "metrolist";
        version = "latest";

        src = ./metrolist-bin;

        # autoPatchelfHook fixes raw binaries so they don't break on NixOS
        # makeWrapper lets us stitch the environment libraries straight to the binary
        nativeBuildInputs = with pkgs; [
          autoPatchelfHook
          makeWrapper
        ];

        buildInputs = nativeDeps ++ [ pkgs.stdenv.cc.cc.lib ];

        dontConfigure = true;
        dontBuild = true;

        installPhase = ''
          runHook preInstall

          mkdir -p $out/share/metrolist
          cp -r Metrolist/* $out/share/metrolist/

          # Create a wrapper executable inside $out/bin/metrolist
          # This handles all environment flags and injects the graphics library paths seamlessly
          makeWrapper $out/share/metrolist/bin/Metrolist $out/bin/metrolist \
            --prefix LD_LIBRARY_PATH : "${pkgs.lib.makeLibraryPath nativeDeps}" \
            --set LC_NUMERIC "C" \
            --set GDK_BACKEND "x11" \
            --set _JAVA_AWT_WM_NONREPARENTING "1" \
            --set SKIKO_RENDER_API "OPENGL" \
            --set SKIKO_WAYLAND "1"

          runHook postInstall
        '';
      };

      devShells.${system}.default = pkgs.mkShell {
        buildInputs = [ pkgs.jdk17 pkgs.git pkgs.protobuf ] ++ nativeDeps;

        # Injects the library path straight to your terminal context during `nix develop`
        shellHook = ''
          export LD_LIBRARY_PATH="${pkgs.lib.makeLibraryPath nativeDeps}:$LD_LIBRARY_PATH"
          echo "Metrolist NixOS Development Environment"
        '';
      };
    };
}
