# Centuria Client 1.0.2

A new offline update log, publisher profile link, translucent in-game pause menu and dust-style theme transition. Original Centuria code/assets remain MIT licensed; third-party components retain their licenses.

## Changes

- Add an offline update history page with current-version notes and earlier releases, live Turkish/English localization and English fallback for other supported languages.
- Add a sidebar GitHub button that opens **https://github.com/ErMuuuu** in the user's default browser when clicked.
- Make the game pause backdrop, central panel and buttons translucent. Retain native action callbacks, keyboard focus, narration, options/mod/feature navigation and save/disconnect behavior. Centuria Features runtime is 1.6.2.
- Dissolve the old light/dark theme into fine drifting grains over the live new theme in about 1.1 seconds. Respect reduced motion; cancel and release the snapshot when interrupted, resized, hidden or replaced. Bound snapshot size and particle work; no idle animation.
- Keep sidebar navigation scrollable in short windows so the GitHub action stays reachable.
- Preserve the merged Arch Linux/CachyOS packaging and Modrinth synced-options import fixes.

## Downloads and setup

| Platform | Archive | Start |
| --- | --- | --- |
| Windows 10/11 x64 | `Centuria-Client-1.0.2-windows-x86_64.zip` | Extract completely; open `Start-Centuria.cmd`. Windows 11 recommended. |
| Linux x86_64 | `Centuria-Client-1.0.2-linux-x86_64.tar.gz` | Extract completely; run `bash ./Centuria-Client.sh`. Optional: `bash ./Install-Shortcuts.sh`. |
| NixOS x86_64 | `Centuria-Client-1.0.2-nixos-x86_64.tar.gz` | Extract completely; run `bash ./Centuria-Client.sh`. Optional: `bash ./Centuria-Client.sh --install-shortcuts`. |

Java is included. Windows is unsigned. Linux targets glibc desktops with GTK 3, X11/XWayland, OpenGL drivers, libsecret and a Secret Service keyring. NixOS uses the separate pinned FHS archive; see [NixOS requirements and validation limits](https://github.com/ErMuuuu/centuria-client/blob/main/docs/NIXOS.md). macOS, ARM64 and 32-bit packages are not supplied. Arch/CachyOS source-package instructions remain available in the repository; this shared release supplies the three portable application archives above.

## Validation and limits

Publication requires successful Windows and Linux builds/packaging and light/dark packaged startup, a separate pinned Nix FHS build/native-linkage/startup job, matching commit/version provenance and verification of all uploaded asset digests.

Local Linux verification passed 27 UI checks in the packaged Java/runtime, a bounded 4K snapshot check, 3,303 pause geometry/bytecode checks, and 32 real Minecraft 26.3 menu checks both standalone and with Fabulously Optimized/Mod Menu. These game tests used isolated synthetic profiles and newly created worlds. They do not certify every device, real account, Minecraft/mod combination or a booted NixOS desktop. Centuria's in-game runtime remains Fabric-specific.

Game files, third-party mods, accounts, tokens, worlds, local tests and backups are excluded from the application downloads. Matching dependency sources and SHA256SUMS accompany the downloads. Restart both the launcher and Minecraft to load the updated UI and game runtime; keep your existing user-data folder.

Publisher: Er_Mu1. Support: erimu5460@gmail.com.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
