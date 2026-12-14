{ lib, buildFHSEnv, writeShellScript, ... }:

# Both the launcher and its downloaded Java/game children stay in this environment.
# No Minecraft, mod, account or home-directory contents are copied into the store.
buildFHSEnv {
  pname = "centuria-nixos";
  version = "1.0.1";
  multiArch = false;
  targetPkgs = p: with p; [
    bash coreutils findutils gnugrep gnused gnutar gzip unzip which
    python3 binutils cacert xdg-utils xdg-user-dirs
    gtk3 glib gsettings-desktop-schemas gdk-pixbuf pango cairo atk
    libsecret dbus cups fontconfig freetype harfbuzz dejavu_fonts
    libGL libglvnd libdrm mesa libgbm vulkan-loader
    libx11 libxext libxrender libxtst libxi libxrandr libxcursor
    libxinerama libxxf86vm libxcb libxkbcommon libxt
    wayland alsa-lib libpulseaudio pipewire openal SDL2 sdl3
    libusb1 udev zlib zstd bzip2 xz openssl libpng libjpeg libuuid
  ];
  profile = ''
    # NixOS supplies the driver's userspace libraries here, including NVIDIA.
    export LD_LIBRARY_PATH="/run/opengl-driver/lib''${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
    export CENTURIA_NIXOS_RUNTIME=1
  '';
  runScript = writeShellScript "centuria-nixos-entry" (builtins.readFile ./run-in-fhs.sh);
  meta = {
    description = "NixOS FHS runtime for Centuria and its Minecraft child processes";
    homepage = "https://github.com/ErMuuuu/centuria-client";
    license = lib.licenses.mit;
    platforms = [ "x86_64-linux" ];
    mainProgram = "centuria-nixos";
  };
}
