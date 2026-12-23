# Centuria on NixOS

Centuria provides a separate **x86_64 NixOS compatibility package** in the [1.4.1 release](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.4.1). It reuses the Linux application/runtime image and adds a pinned Nix FHS environment for the launcher and its downloaded Java/game children. Use the separate NixOS archive on NixOS.

## Start the NixOS archive

Extract `Centuria-Client-1.4.1-nixos-x86_64.tar.gz` completely to a permanent folder, then run:

```sh
bash ./Centuria-Client.sh
# Native linkage check without opening the window:
bash ./Centuria-Client.sh --check
# Optional user application-menu / desktop shortcuts:
bash ./Centuria-Client.sh --install-shortcuts
```

Keep the entire directory together. Rerun shortcut installation after moving it. The shortcut command obtains Python inside the pinned environment; a separate host Python installation is unnecessary. The normal shortcut installer points back to the Nix-aware entry script.

The first start downloads the Nix runtime closure. Subsequent starts reuse the Nix store. Nix command/flakes support is enabled for this command only; no global Nix setting, root installation, system library symlink or `nix-ld` configuration is applied. The input is pinned by an immutable NixOS 26.11 release URL and the content hash in `nixos/flake.lock`; updating it is an explicit source maintenance step.

The application bundle, Minecraft downloads, worlds, accounts and backups stay outside the Nix store. Only the small `nixos/` definition directory is used as a flake source. The host helper encodes spaces, Unicode, `#` and `?` in that directory's path and avoids parent Git discovery. Do not move a private home directory into a flake source or replace the helper with a path to the entire development workspace.

## Desktop requirements

- NixOS on x86_64, a working Nix installation and permission to create user namespaces. No ARM64, 32-bit or macOS binary is supplied.
- An X11 desktop or **XWayland** under a Wayland compositor. The wrapper selects GTK's X11 backend for JavaFX 21. It does not enable XWayland or modify the compositor automatically.
- Working host graphics drivers. The environment includes OpenGL/Vulkan loader dependencies and retains access to `/run/opengl-driver/lib` for NixOS driver integration. GPU-specific support, including NVIDIA, still needs testing on the actual device.
- A desktop D-Bus session and an unlocked **Secret Service** provider for Microsoft session storage. Including `libsecret` is not the same as starting a keyring. Existing GNOME Keyring, KWallet or configured KeePassXC providers can be used; no second provider is started automatically.

For a minimal desktop without a provider, one possible NixOS configuration is:

```nix
services.gnome.gnome-keyring.enable = true;
```

Review it in your own system configuration and rebuild/log in normally. Do not add a second provider if your desktop already supplies one. Auto-unlock/PAM setup depends on the display manager; see the [NixOS Secret Service documentation](https://wiki.nixos.org/wiki/Secret_Service). Centuria keeps its no-plaintext-fallback policy when secure storage is unavailable.

GTK, X11, font, audio, OpenAL, SDL2/SDL3, USB and common compression/TLS libraries are provided by the environment. DejaVu fonts are included so a minimal environment can render JavaFX. The launcher uses DejaVu Sans inside the NixOS runtime to avoid platform-specific font substitution and layout changes. Bundled/downloaded Java binaries keep their original contents and hashes; they are run inside the compatibility environment instead of patched in place. See [NixOS's guidance for prebuilt executables](https://nixos.org/manual/nixos/stable/index.html) and the [Nixpkgs FHS environment documentation](https://nixos.org/manual/nixpkgs/stable/#sec-fhs-environments).

## Use an existing Linux image

From a source checkout, the same runtime can wrap a fully extracted Linux archive or raw jpackage image:

```sh
bash ./start-nixos.sh /absolute/path/to/Centuria-Client-1.4.1-linux-x86_64
bash ./start-nixos.sh --check /absolute/path/to/Centuria-Client-1.4.1-linux-x86_64
```

This is an application-image wrapper, not a reproducible Gradle source build. Do not run the raw bundled ELF executable directly on NixOS. The ordinary Linux archive remains intended for conventional glibc desktops; use the NixOS archive/helper on NixOS.

## Optional declarative application menu

You may import `nixos/module.nix` from a trusted local copy and reference the extracted package by **string**, not a Nix path literal:

```nix
{
  imports = [ /absolute/path/to/centuria/nixos/module.nix ];
  programs.centuria-client = {
    enable = true;
    packageDirectory = "/home/alex/Applications/Centuria-Client-1.4.1-nixos-x86_64";
  };
}
```

The module adds a `centuria-client` command and desktop entry without copying the application/data into the store. It does not download or modify the referenced directory and does not enable a keyring or graphics settings. Direct module imports use the system's `pkgs`; the portable entry uses the locked Nixpkgs input. The module was evaluated with NixOS 26.11; other Nixpkgs versions are not certified.

## Validation and limits

The pinned environment was built using official Nix 2.36.1 in an isolated local test store. Native linkage checks passed. The actual jpackage executable opened in **light and dark themes inside Nix FHS**, with the bundled Temurin Java, Centuria title/icons and rendered frames. Local checks loaded libsecret, OpenAL, SDL3, OpenGL and X11 and ran a child Java process in that same environment. A missing-font startup failure was reproduced and fixed by including the fallback fonts.

These checks ran on CachyOS/Hyprland using the Nix-built environment, not a booted NixOS desktop. They do not establish live Microsoft sign-in, every GPU/audio device, every mod/Java version or real-account Minecraft gameplay on NixOS. The 1.2.2 release passed its separate pinned-FHS build and packaged light/dark startup job, Windows and conventional Linux checks, and uploaded asset-digest verification before publication. A full NixOS VM/physical-device session remains to be completed.

The FHS environment provides compatibility; it is **not a security boundary for untrusted mods**. The application retains normal access to the user's files/session as needed. [Token trust boundaries](TOKEN-SECURITY.md) still apply. No Minecraft, third-party mod, account or world files are shipped in the archive.

## Updating from 1.1.0 or earlier

Users of 1.1.0 or earlier should install 1.4.1 manually once. Versions 1.2.x already include the updater. Writable portable Windows/Linux app images can then use **Download and restart**. System-managed and separate NixOS FHS installations use manual/package-manager updates. Account sessions, settings, modpacks and worlds remain at the existing data root. See [updates and proxy](UPDATES-AND-PROXY.md).

Centuria 1.3.0 can also use a verified Microsoft session without a working Secret Service provider: credentials then stay only in launcher memory, and the user signs in again after closing it. A keyring remains necessary to remember sessions across restarts. Published older packages retain their documented requirements.
