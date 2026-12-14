# Centuria Client 1.0.1

Security and resource improvements for the Windows, Linux and NixOS release. Original Centuria code/assets remain MIT licensed; third-party components retain their licenses.

## Changes

- Bound HTTP response sizes and complete-body timeouts; preserve existing files with unique staged downloads and checksum validation before adoption.
- Refuse unsafe redirects and avoid including endpoint/response credentials in transfer errors.
- Verify and repair cached Minecraft client JARs and assets; reuse trustworthy session receipts for unchanged files.
- Validate imported feature filenames; preserve conflicting mod files and use pack transaction/symlink checks for feature toggles.
- Bound artwork, metadata caches and preview jobs; cancel replaced mod scans and reduce repeated work.
- Preserve loader identity when restoring Fabric, Forge, NeoForge, Quilt and Vanilla Centuria archives.
- Update OpenJFX to 21.0.13.1, with matching pinned source archives and license notices.
- Fix version-dependent startup/package checks and explicit light/dark CI fixtures.
- Add a separate NixOS archive with pinned FHS dependencies, fallback fonts, desktop integration and a dedicated startup gate.

[Detailed review, validation and limits](https://github.com/ErMuuuu/centuria-client/blob/main/docs/SECURITY-OPTIMIZATION-2026-12-14.md).

## Downloads and setup

| Platform | Archive | Start |
| --- | --- | --- |
| Windows 10/11 x64 | `Centuria-Client-1.0.1-windows-x86_64.zip` | Extract completely; open `Start-Centuria.cmd`. Windows 11 recommended. |
| Linux x86_64 | `Centuria-Client-1.0.1-linux-x86_64.tar.gz` | Extract completely; run `bash ./Centuria-Client.sh`. Optional: `bash ./Install-Shortcuts.sh`. |
| NixOS x86_64 | `Centuria-Client-1.0.1-nixos-x86_64.tar.gz` | Extract completely; run `bash ./Centuria-Client.sh`. Optional: `bash ./Centuria-Client.sh --install-shortcuts`. |

Java is included. Windows is unsigned. Linux targets glibc desktops with GTK 3, X11/XWayland, OpenGL drivers, libsecret and a Secret Service keyring. NixOS uses the separate pinned FHS archive; see the [NixOS requirements and validation limits](https://github.com/ErMuuuu/centuria-client/blob/main/docs/NIXOS.md). macOS, ARM64 and 32-bit packages are not supplied.

The shared release workflow requires Windows/Linux builds and separate Nix FHS validation, packaged startup checks and uploaded asset digest verification before publication. Local validation uses synthetic profiles; it does not certify every real account, GPU, distribution or Minecraft/mod combination. No FPS improvement is claimed. Centuria's in-game runtime remains Fabric-specific.

Game files, third-party mods, accounts, tokens, worlds, local tests and backups are excluded. Keep the corresponding dependency-source archives and checksums with the download. Restart Centuria and any running game to use the new launcher/runtime files; preserve your existing user-data folder.

Publisher: Er_Mu1. Support: erimu5460@gmail.com.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
