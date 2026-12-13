# Centuria Client

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="launcher/src/main/resources/images/centuria-logo-dark.png">
  <img alt="Centuria Client" src="launcher/src/main/resources/images/centuria-logo-light.png" width="160">
</picture>

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**

**A cross-platform Minecraft: Java Edition launcher/client for Windows and Linux. NixOS is excluded from the supported distribution target.**

Windows and Linux are first-class platforms, with downloads published together in the same release. The project remains in development.
Publisher and maintainer: **Er_Mu1**. Support/contact: **https://discord.com/users/896627881655042069**.

Originally created by **Er_Mu1**. Centuria's original code and assets are open source under the [MIT license](LICENSE). You may use, modify, redistribute and sell them; retain the license and copyright notice. No additional permission or payment to the author is required. Third-party components retain their own licenses.

- [Privacy](docs/legal/PRIVACY.md)
- [Terms](docs/legal/TERMS.md)
- [MIT license — original Centuria code/assets](LICENSE)
- [Third-party licenses and notices](launcher/src/legal/THIRD-PARTY-NOTICES.txt)
- [Publisher tasks before a public application release](docs/PUBLISHING.md)

## Platforms, downloads and recommendations

| Platform | Availability | Verification |
| --- | --- | --- |
| Windows 10/11 **x64** | [Portable Windows ZIP](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.0.0), Java included; [instructions](docs/WINDOWS.md). **Windows 11 recommended.** | Clean Windows CI build and packaged launcher startup in light/dark themes passed. Windows 10/11 consumer installations and real-account gameplay still need testing. |
| Linux **x86_64** — all distributions targeted except NixOS | [Portable Linux archive](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.0.0), Java included; [instructions](docs/LINUX.md). | Locally checked on **CachyOS/Hyprland**; release startup is also checked on an Ubuntu CI runner with Xvfb. Distribution coverage beyond these environments remains to be verified; NixOS is outside the support target. |
| NixOS, macOS, ARM64, 32-bit systems | No supported public build at present. | Not verified; platform-related code alone does not establish support. |

**Windows:** Extract the entire ZIP and open `Start-Centuria.cmd` or `app/Centuria Launcher.exe`. **Linux:** Extract the entire archive and run `bash ./Centuria-Client.sh`; optional shortcuts are installed with `bash ./Install-Shortcuts.sh`. Both packages include Java. The Windows build is unsigned. The shared [1.0.0 release](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.0.0) includes both platforms, matching dependency sources and checksums.

**Recommended setup:**

- Use a maintained **Windows 11 x64** installation or an updated **Linux x86_64** desktop. Windows 10 is a compatibility target; [Microsoft's standard Windows 10 support has ended](https://support.microsoft.com/en-us/windows/deployment/updates-lifecycle/windows-10-support-has-ended-on-october-14-2025).
- Use current graphics drivers and an SSD where possible. Minecraft version, mods, shaders and resource packs determine the actual CPU/GPU, memory and disk requirements; Centuria has no separately benchmarked hardware minimum. Check the [official Java Edition requirements](https://www.minecraft.net/en-us/article/minecraft-java-edition-system-requirements) for your game version.
- Start with Centuria's **automatic RAM allocation** and leave memory for the operating system. Do not allocate all system RAM to Minecraft; see [Minecraft's memory-allocation guidance](https://help.minecraft.net/hc/en-us/articles/39083573916941).
- Linux distribution support targets all distributions except **NixOS**, subject to the native runtime requirements. The current archive is for **x86_64 glibc-based desktops**; musl-only systems need a compatible runtime environment and have not been validated.
- On Linux, install **GTK 3**, graphics/OpenGL drivers, **X11/XWayland**, **libsecret** and a running **Secret Service keyring**. Building from source requires **JDK 21** on either platform. The launcher selects/downloads game Java runtimes separately when needed.
- Internet is required for Microsoft sign-in and initial game/mod downloads; playing requires your own valid **Minecraft: Java Edition** entitlement. No game files or account credentials are supplied.

These are development builds. A successful launcher startup is not a guarantee for every loader, Minecraft version, modpack or graphics driver; real-account sign-in and gameplay are not part of the Windows CI checks.

## Implemented in the development client

- Microsoft account sign-in using the device-code flow, Java Edition entitlement checks and operating-system secure session storage.
- Modrinth mod browsing, modpack management and one-time local imports from supported launchers.
- Multiple loader/install paths, including Fabric, Forge, NeoForge and Quilt; supported combinations vary.
- 3D skin preview, confirmed uploads, disk-backed history and account-specific privacy controls.
- In-game zoom and other client features where supported, plus themed menus and interface animations.
- Light/dark/system themes and optional Discord Rich Presence, disabled by default for new installations.

This repository contains the source code and build instructions. It does not include Minecraft game files or private account data. Windows and Linux downloads are published separately in [Releases](https://github.com/ErMuuuu/centuria-client/releases), with a bundled Java runtime, matching dependency sources and checksums. The client remains in development.

## Development

Use JDK 21 and the pinned Gradle wrapper. Dependencies are downloaded on the first build.

```sh
chmod +x gradlew start-dev.sh start-linux.sh tools/*.sh
./gradlew :launcher:installDist
./start-dev.sh
```

Windows build/download instructions are in [docs/WINDOWS.md](docs/WINDOWS.md); use `gradlew.bat :launcher:installDist` and `start-windows.cmd` for development. Linux/CachyOS setup is described in [docs/LINUX.md](docs/LINUX.md). No Minecraft purchase, account, access token or private game data is included in the source. Playing requires the user's valid Java Edition entitlement and Microsoft sign-in.

Minecraft game files are obtained on the user's device from authorized sources; do not attach game JARs, game asset caches or modded game distributions to this repository's releases. Original Centuria mods are built from source. Third-party dependencies and the optional Fabulously Optimized preset retain their own licenses and credits. MIT does not relicense them.

The fallback mannequin and abstract home artwork are original procedural assets, reproducible with `python3 tools/generate-original-assets.py`. Installed game artwork can be displayed locally; it is not bundled as fallback artwork. The supplied Centuria logo is separate from Minecraft/Microsoft branding.

## Data and privacy controls

Account sessions use the operating system's secure credential store. The app provides its privacy notice, terms and licenses through **Legal & privacy** and **Settings → Privacy**. Skin history recording can be disabled. History clearing and account/local-skin removal require confirmation and never delete original user PNGs, worlds or modpacks.

Game data, caches, verification files, release archives, credentials and local backups are excluded by `.gitignore`; see [GitHub source preparation](docs/GITHUB-PREPARATION.md). This repository's developer tests use synthetic accounts; never commit real credentials. Large/private local backup material must not be uploaded separately.

The current development version supports multiple loader/install paths. Not every loader/version/mod combination has been tested in a real game session. No measured FPS gain or endorsement is claimed. See the documentation for [loaders](docs/LOADER-CATALOG.md), [skin history](docs/SKIN-HISTORY.md) and the [optional preset](docs/FABULOUSLY-OPTIMIZED.md).
