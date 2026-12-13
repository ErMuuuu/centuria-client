# Centuria Client 1.0.0

**Windows and Linux are both first-class platforms. Linux distribution support targets all distributions except NixOS, subject to the x86_64/native runtime requirements below.**

A shared Windows and Linux development release, built from the same source commit. Original Centuria code/assets are MIT licensed.

| Platform | Download | Start |
| --- | --- | --- |
| Windows 10/11 x64 | `Centuria-Client-1.0.0-windows-x86_64.zip` | Extract the entire ZIP and open `Start-Centuria.cmd` or `app/Centuria Launcher.exe`. Windows 11 is recommended. |
| Linux x86_64 | `Centuria-Client-1.0.0-linux-x86_64.tar.gz` | Extract the archive and run `bash ./Centuria-Client.sh`. Optional shortcuts: `bash ./Install-Shortcuts.sh`. |

Java is included in both packages. Linux requires GTK 3, X11/XWayland, working graphics/OpenGL drivers, libsecret and a running Secret Service keyring. The Linux archive targets glibc-based desktops; musl-only systems need a compatible runtime environment and have not been validated. NixOS is excluded from the support target. The shortcut helper requires Python 3. The Windows package is unsigned. macOS, ARM64 and 32-bit builds are not supplied.

## Included features

Microsoft account sign-in with Java Edition entitlement checks and OS-protected session storage; independent modpacks and one-time imports from supported launchers; loader selection and compatibility badges; 3D skin previews and disk-backed history; light/dark themes; Centuria in-game features on supported Fabric paths; and optional Discord Rich Presence, off by default for new installations.

English is the default launcher language. Public documentation, legal notices and package instructions are in English. Optional localization resources remain available through language settings.

## Validation and limits

Both application packages are built and checked on clean CI runners. Packaged launcher startup is checked in light and dark themes on Windows and on Linux under Xvfb. The Linux port has also been checked locally on CachyOS/Hyprland. CI uses isolated synthetic profiles and never real Microsoft credentials or existing worlds.

Real Microsoft sign-in, every GPU/distribution/Windows installation, and all Minecraft/loader/mod combinations are not certified by these checks. Centuria remains in development. Its custom in-game runtime is Fabric-specific. Manual Linux light/dark selection works; automatic Linux system-theme following currently defaults to dark.

No downloaded Minecraft game files, accounts, tokens, worlds, local test fixtures or private backups are included. Use your own licensed Minecraft: Java Edition account; initial game/mod/runtime downloads require internet access.

## Licenses and integrity

`Centuria-Client-1.0.0-dependency-sources.zip` provides matching Temurin, OpenJFX and MinecraftAuth source archives for both platform packages. Dependency JARs remain unmodified, separate and replaceable. Runtime legal notices and library licenses stay inside the packages. Third-party licenses remain applicable; MIT does not relicense Minecraft or other third-party content.

`SHA256SUMS.txt` contains hashes for both application archives and the dependency sources. The release workflow verifies platform provenance and uploaded GitHub asset digests before publishing.

Publisher: Er_Mu1. Support: erimu5460@gmail.com.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
