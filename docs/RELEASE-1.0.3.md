# Centuria Client 1.0.3

A cleaner sidebar and a lighter theme transition, with an updated offline history page. Original Centuria code/assets remain MIT licensed; third-party components retain their licenses.

## Changes

- Group Play, Mods, Modpacks and Features directly together; remove the Library and App section headings.
- Move Account and Settings to the bottom. Place icon-only GitHub and Update log shortcuts just above them, with hover descriptions, keyboard focus and localized accessible names. The GitHub logo opens https://github.com/ErMuuuu in the default browser on click.
- Replace the costly per-frame pixel-mask processing with one asynchronously captured image and a small dust layer. Shorten the transition to about 0.72 seconds and remove the fixed ~30 fps throttle.
- Simplify the effect on slow frames. Rapid theme changes cancel pending/active effects and apply the latest choice without repeated image captures. Reduced motion and cleanup on resize, hide, minimize or root replacement remain supported.
- Add a dedicated 1.0.3 update-log entry while keeping 1.0.2, 1.0.1 and 1.0.0 history available offline, with Turkish/English text and English fallback for other supported languages.

## Downloads and setup

| Platform | Archive | Start |
| --- | --- | --- |
| Windows 10/11 x64 | `Centuria-Client-1.0.3-windows-x86_64.zip` | Extract completely; open `Start-Centuria.cmd`. Windows 11 recommended. |
| Linux x86_64 | `Centuria-Client-1.0.3-linux-x86_64.tar.gz` | Extract completely; run `bash ./Centuria-Client.sh`. Optional: `bash ./Install-Shortcuts.sh`. |
| NixOS x86_64 | `Centuria-Client-1.0.3-nixos-x86_64.tar.gz` | Extract completely; run `bash ./Centuria-Client.sh`. Optional: `bash ./Centuria-Client.sh --install-shortcuts`. |

Java is included. Windows is unsigned. Linux targets glibc desktops with GTK 3, X11/XWayland, OpenGL drivers, libsecret and a Secret Service keyring. NixOS uses the separate pinned FHS archive; see [NixOS requirements and validation limits](https://github.com/ErMuuuu/centuria-client/blob/main/docs/NIXOS.md). macOS, ARM64 and 32-bit packages are not supplied. Arch/CachyOS source-package instructions remain available in the repository; this shared release supplies the three portable application archives above.

## Validation and limits

Publication requires successful Windows and Linux builds/packaging and light/dark packaged startup, a separate pinned Nix FHS build/native-linkage/startup job, matching commit/version provenance and verification of all uploaded asset digests.

Local Linux checks cover the update history, sidebar navigation, exact GitHub profile target, live language changes, reduced motion and rapid theme changes, asynchronous capture cancellation, slow-frame fallback and cleanup. A 4K-source snapshot remains bounded near 600,000 pixels. In a same-machine software-rendered comparison, the p95 pulse interval fell from about 54.6 ms to 35.3 ms and the longest interval from 145.2 ms to 66.2 ms. These are local measurements, not a universal FPS guarantee.

The unchanged in-game runtime was previously checked with isolated synthetic profiles and new worlds in Minecraft 26.3, both standalone and with Fabulously Optimized/Mod Menu. Nix FHS CI checks do not certify a booted NixOS desktop, every GPU, real account or mod combination. Centuria's in-game runtime remains Fabric-specific.

Game files, third-party mods, accounts, tokens, worlds, local tests and backups are excluded from the application downloads. Matching dependency sources and SHA256SUMS accompany the downloads. Restart both the launcher and Minecraft to load the updated UI and game runtime; keep your existing user-data folder.

Publisher: Er_Mu1. Support: erimu5460@gmail.com.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
