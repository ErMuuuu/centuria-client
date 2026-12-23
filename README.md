![Centuria Client — cross-platform Minecraft Java client for Windows and Linux](docs/images/centuria-banner.png)

# Centuria Client

<p>
  <a href="https://github.com/ErMuuuu/centuria-client/releases/download/v1.4.1/Centuria-Client-1.4.1-windows-x86_64.zip"><img src="docs/images/download-windows.svg" alt="Download for Windows x86_64" width="280"></a>
  <a href="https://github.com/ErMuuuu/centuria-client/releases/download/v1.4.1/Centuria-Client-1.4.1-linux-x86_64.tar.gz"><img src="docs/images/download-linux.svg" alt="Download for Linux x86_64" width="280"></a>
</p>

**1.4.1 · Java included · Windows, Linux and NixOS**

[Release notes and checksums](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.4.1) · [Windows setup](docs/WINDOWS.md) · [Linux setup](docs/LINUX.md) · [NixOS setup](docs/NIXOS.md) · [Report a bug](https://github.com/ErMuuuu/centuria-client/issues/new?template=bug-report.yml)

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**

**A cross-platform Minecraft: Java Edition launcher/client for Windows and Linux. A dedicated NixOS compatibility archive is available in the shared 1.4.1 release.**

Windows and Linux are first-class platforms, with their downloads and the separate NixOS archive published together in the same release. The project remains in development.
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
| Windows 10/11 **x64** | [Portable Windows ZIP](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.4.1), Java included; [instructions](docs/WINDOWS.md). **Windows 11 recommended.** | Windows CI build, proxy/update regressions, native self-update with data preservation and packaged light/dark startup passed. Windows 10/11 consumer installations and real-account gameplay still need testing. |
| Linux **x86_64** — conventional glibc distributions | [Portable Linux archive](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.4.1), Java included; [instructions](docs/LINUX.md). | Locally checked on **CachyOS/Hyprland**; native self-update/data preservation and light/dark startup are also checked on an Ubuntu CI runner with Xvfb. Distribution coverage beyond these environments remains to be verified. NixOS uses the separate runtime below. |
| NixOS **x86_64** | [Portable NixOS archive](https://github.com/ErMuuuu/centuria-client/releases/download/v1.4.1/Centuria-Client-1.4.1-nixos-x86_64.tar.gz), Java included; [instructions](docs/NIXOS.md). | Pinned Nix FHS build and packaged light/dark startup passed in release CI; native-library/child-Java checks also passed locally on CachyOS. A booted NixOS desktop/GPU/keyring/gameplay session remains unverified. |
| macOS, ARM64, 32-bit systems | No supported public build at present. | Not verified; platform-related code alone does not establish support. |

**Windows:** Extract the entire ZIP and open `Start-Centuria.cmd` or `app/Centuria Launcher.exe`. **Linux:** Extract the entire archive and run `bash ./Centuria-Client.sh`; optional shortcuts are installed with `bash ./Install-Shortcuts.sh`. **NixOS:** Extract the separate archive and run `bash ./Centuria-Client.sh`; optional shortcuts use `bash ./Centuria-Client.sh --install-shortcuts`. All three packages include Java. The Windows build is unsigned. The shared [1.4.1 release](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.4.1) includes Windows, Linux and NixOS, matching dependency sources and checksums.

**Recommended setup:**

- Use a maintained **Windows 11 x64** installation or an updated **Linux x86_64** desktop. Windows 10 is a compatibility target; [Microsoft's standard Windows 10 support has ended](https://support.microsoft.com/en-us/windows/deployment/updates-lifecycle/windows-10-support-has-ended-on-october-14-2025).
- Use current graphics drivers and an SSD where possible. Minecraft version, mods, shaders and resource packs determine the actual CPU/GPU, memory and disk requirements; Centuria has no separately benchmarked hardware minimum. Check the [official Java Edition requirements](https://www.minecraft.net/en-us/article/minecraft-java-edition-system-requirements) for your game version.
- Start with Centuria's **automatic RAM allocation**: about 25% of detected system RAM, rounded to 512 MB steps, with operating-system headroom. The automatic maximum is refreshed at startup and before each game launch; existing manual choices are preserved. Do not allocate all system RAM to Minecraft; see [Minecraft's memory-allocation guidance](https://help.minecraft.net/hc/en-us/articles/39083573916941).
- Linux targets conventional glibc desktops plus NixOS through its [separate pinned runtime](docs/NIXOS.md), subject to the native runtime requirements. The current archive is for **x86_64 glibc-based desktops**; musl-only systems need a compatible runtime environment and have not been validated.
- On Linux, install **GTK 3**, graphics/OpenGL drivers, **X11/XWayland**, **libsecret** and a running **Secret Service keyring** for remembered Microsoft sessions. Centuria 1.4.1 can instead keep a verified session only in memory; sign in again after closing the launcher. Older published packages still require the keyring. Building from source requires **JDK 21** on either platform. The launcher selects/downloads game Java runtimes separately when needed.
- Internet is required for Microsoft sign-in and initial game/mod downloads; playing requires your own valid **Minecraft: Java Edition** entitlement. No game files or account credentials are supplied.

These are development builds. A successful launcher startup is not a guarantee for every loader, Minecraft version, modpack or graphics driver; real-account sign-in and gameplay are not part of the Windows CI checks.

## Help and recovery

Open **Help & recovery** in the launcher sidebar to check Java, memory allocation, disk space, Centuria settings and basic Fabric JAR metadata. Export a compact diagnostic summary without raw logs, account details or server addresses. Common game-exit hints are also shown in the console.

Centuria keeps up to **10 local snapshots per settings file** before changes to its HUD, crosshair, feature, Workshop and profile settings. Select a pack and component to create or restore a snapshot while that pack is stopped; restoring preserves the current state for undo. These snapshots cover Centuria settings, not accounts, worlds or the whole modpack. See [recovery details](docs/RECOVERY.md). Saved feature changes and applied profiles now show brief in-game confirmations.

### Recovery center · 1.4.0

Actual launcher captures with an isolated test pack; no real account is loaded.

| Dark theme | Light theme |
| --- | --- |
| ![Help and recovery in dark theme](docs/images/recovery-dark.png) | ![Help and recovery in light theme](docs/images/recovery-light.png) |

## Screenshots

Actual **1.2.0** JavaFX launcher captures at 1280×800, taken on CachyOS/Hyprland with an isolated, empty **Centuria Demo** pack. No real account, credentials or personal game files are shown. The proxy address is an example; no proxy connection is made for these captures.

| Dark theme · 1.2.0 | Light theme · 1.2.0 |
| --- | --- |
| ![Centuria 1.2.0 launcher in dark theme with update and proxy controls](docs/images/launcher-dark.png) | ![Centuria 1.2.0 launcher in light theme](docs/images/launcher-light.png) |

| Game proxy | Per-pack feature controls |
| --- | --- |
| ![SOCKS5 proxy type, address and port in Centuria 1.2.0](docs/images/proxy-120.png) | ![Current per-pack feature search, categories and controls](docs/images/features.png) |

<details>
<summary>Account connection screen</summary>

![Microsoft account connection screen in Centuria 1.2.0](docs/images/accounts-120.png)

</details>

## What Centuria includes

| Feature | What you can do |
| --- | --- |
| **Launcher updates** | Check for a newer stable release at startup, then choose **Download and restart**. Portable Windows/Linux builds verify the download, replace only the app image and keep a recovery image. Existing accounts, sessions, modpacks and worlds stay at their current data root. [Behavior and limits](docs/UPDATES-AND-PROXY.md). |
| **Game proxy** | Choose SOCKS5, SOCKS4/SOCKS4a or HTTP CONNECT with an address and port in the lower sidebar. Routes Minecraft server TCP, status/pong and legacy pings without a direct fallback. Applies to the next supported Fabric/Legacy Fabric launch; launcher downloads, sign-in, DNS/SRV and mod UDP are separate. [Proxy details](docs/UPDATES-AND-PROXY.md#game-proxy). |
| **Accounts and Skin Studio** | Sign in with Microsoft, switch accounts, rotate/zoom a 3D skin preview, choose Classic or Slim arms, inspect outer layers and preview a local PNG before confirming an upload. |
| **Reusable skin history** | Browse recent skins below the 3D preview. Files are read from their recorded paths; bounded rename recovery and verified disk copies help when originals move or disappear. Selecting a thumbnail stages a local draft; it never uploads automatically. [Details](docs/SKIN-HISTORY.md). |
| **Background skin preparation** | A delayed, low-priority job prepares the account head and initial preview without sign-in prompts or continuous polling. [Details](docs/LOADERS-AND-SKIN-WARMUP.md). |
| **Mod and modpack management** | Browse Modrinth, manage separate pack directories, enable/disable installed mods, review updates, import packs and restore backups. Disabled mod files are preserved for reuse. |
| **Migration from other launchers** | Discover packs from Modrinth, Prism/MultiMC/PolyMC, CurseForge, ATLauncher, Lunar, Badlion and compatible Minecraft profiles. Choose what to copy once; imported packs remain independent. Proprietary cosmetics and closed client features are not converted. [Details](docs/LAUNCHER-MIGRATION.md). |
| **Loader identities and version choices** | Colored loader badges and version-aware choices for Fabric, Forge, NeoForge, Quilt and historical loaders. Some legacy paths require complete local profiles, agents or patches. The catalogue includes 1.8.9–26.3 and historical versions; each loader has its own compatible range. [Catalogue and limits](docs/LOADER-CATALOG.md). |
| **Built-in in-game controls** | Per-pack zoom, freelook, toggle sprint/sneak, fullbright, night vision and no hurt camera on supported Fabric paths. Default zoom is **hold C**; Left Alt is excluded. Extra features such as dynamic lighting and 3D skin layers resolve compatible third-party mods. Follow the rules of the server you join. |
| **Workshop, crosshair and profiles** | Right Shift or pause → Client Features opens search, favorites and categories. Customize the crosshair, arrange 15 HUD widgets with group selection/alignment/undo and save/share local profiles. Opt in to exact server-specific profile switching with automatic return on disconnect. Added optional launcher cards cover maps, replay, voice and inventory/chat tools. [Controls and compatibility](docs/WORKSHOP.md). |
| **Pause menu and themed settings** | A crisp, translucent Esc menu with three centered actions, white logo, enabled-feature/keybind list, live player preview and [in-game Skin Studio](docs/IN-GAME-SKIN-STUDIO.md), with PNG selection, Classic/Slim and a rotatable 3D preview. Applying a skin uses the running game session even when the launcher is closed. Related settings, mod and feature screens retain Centuria styling on supported modern Fabric versions, with native save/quit and settings actions. [Screen coverage](docs/ESC-UI.md). |
| **Desktop comfort** | Light/dark themes with a dust dissolve, offline update history, publisher GitHub link, subtle click and toggle transitions, reduced-motion controls, automatic RAM allocation, window preferences and optional Discord Rich Presence, disabled by default for new installations. |
| **Privacy controls** | OS-protected or clearly marked memory-only Microsoft sessions, expanded log redaction, skin-history opt-out and confirmation before account/local-skin removal. No account credentials or Minecraft files are included in this repository. [Security review and limits](docs/TOKEN-SECURITY.md). |

Centuria's custom in-game runtime remains **Fabric-specific**. Loader launch paths do not mean that Centuria's zoom, HUD or menu styling runs on every loader. Local demo captures and synthetic checks do not establish real-account gameplay compatibility for every version or device.

## 1.4.1: in-game Skin Studio

Change your Minecraft account skin from the pause menu with the launcher closed. Select a PNG, inspect the 3D preview, choose Classic or Slim, then confirm with **Apply to account**. An expired game session requires signing in again and restarting Minecraft; updated skins may require rejoining the server.

![Native in-game Skin Studio with a selected PNG and Slim preview](docs/images/skin-studio-ingame.png)

Pre-release native Minecraft 26.3 capture with a synthetic test identity. Applying is disabled without a valid game session; no real account is shown or changed.

[Skin Studio details](docs/IN-GAME-SKIN-STUDIO.md) · [1.4.1 release notes](docs/RELEASE-1.4.1.md)

## Proportional RAM recommendations

Automatic game memory now follows roughly **25% of detected total RAM**, rounded to 512 MiB steps, instead of stopping at a fixed 4 GiB. For example: 16 GiB → 4 GiB, 32 GiB → 8 GiB and 64 GiB → 16 GiB. The maximum is recalculated at startup and before launching Minecraft; the initial heap stays small. Existing manual/legacy selections are preserved, and new installations start in automatic mode.

[Memory policy and limits](docs/MEMORY-ALLOCATION.md)

## 1.3.0: Centuria Workshop

Features now use an icon-card grid with smooth scrolling, search, categories and favorites. Customize a four-shape crosshair, arrange 15 symbolic HUD widgets, Shift-select and align groups, and undo/redo the last 50 edits. Save/import/export profiles or link them to exact multiplayer servers, with automatic return to the previous setup on disconnect or after an interrupted session.

Microsoft sign-in and game ownership remain required. A missing/locked credential store can now use a clearly marked memory-only session; sign in again after fully closing the launcher. Secure persistence remains preferred when available. Optional launcher integrations add maps, replay, proximity voice and inventory/chat tools for compatible packs. The pause menu includes the white Centuria logo and wordmark.

![Symbolic HUD widgets](docs/images/hud-symbols.png)

[Feature menu and settings captures](docs/WORKSHOP.md) · [White pause branding](docs/images/pause-white-logo.png) · [1.3.0 release notes](docs/RELEASE-1.3.0.md)

**Updating from 1.2.x:** close Minecraft and choose **Download and restart** in a writable portable Windows/Linux installation. Existing accounts, settings, profiles, modpacks and worlds remain at the current data root. NixOS and system-managed installations use manual/package-manager updates.

## 1.2.2: application menu and taskbar

Portable Windows/Linux builds now register **Centuria Client** in the current user's application menu on first launch. Windows shortcuts share the running process's stable taskbar identity. Linux desktop entries point directly at the installed logo to bypass stale icon-theme caches. Run `Install-Shortcuts.cmd` (Windows) or `bash ./Install-Shortcuts.sh` (Linux) for desktop shortcuts, then pin Centuria using your desktop's menu. Keep the extracted folder in a permanent location.

**1.2.0/1.2.1 users:** close Minecraft and choose **Download and restart**. Account sessions, modpacks and worlds remain at their current data root. NixOS and system-managed installations use manual/package-manager updates. Includes the 1.2.1 e4mc crash fix.

[1.2.2 release notes](docs/RELEASE-1.2.2.md)

## 1.2.1: e4mc startup fix

Fixes the Minecraft 26.3 startup crash caused by the proxy hook changing the Netty operation signature expected by e4mc. Runtime 1.9.1 preserves the original connect overloads while retaining proxy routing. An isolated session with e4mc and the performance pack reaches the title screen; executable bytecode checks and Minecraft 1.21.1 proxy status/legacy-ping/login checks cover the regression.

**1.2.0 users:** choose **Download and restart**, then restart Minecraft. **1.1.0 and earlier:** manually install the current package once. Existing account data, modpacks and worlds stay at their current location.

[1.2.1 release notes](docs/RELEASE-1.2.1.md) · [Cause and regression evidence](docs/E4MC-PROXY-COMPAT.md)

## 1.2.0: updates and game proxy

The lower sidebar now includes startup update checks, **Download and restart**, and game-proxy settings. Updates verify the platform package, preserve the current data directory and restart the native launcher; a failed startup restores the previous app image. Windows and Linux CI exercise the complete native replacement/restart and check unchanged synthetic account, session-vault, proxy, modpack and world files.

**Coming from 1.1.0 or earlier? Install 1.2.0 manually once.** Those older binaries do not contain the updater. After that, writable portable Windows/Linux installations can update with the button. Development runs, system-managed packages and the separate NixOS FHS package use manual/package-manager updates.

[1.2.0 release notes](docs/RELEASE-1.2.0.md) · [Update and proxy controls](docs/UPDATES-AND-PROXY.md)

## 1.1.0: editable HUD and native layouts

Right Shift opens Client Features and the HUD editor. FPS, CPS, ping and keystrokes can be positioned and scaled independently, with per-pack opacity/visibility. Minecraft keeps its original title and settings layout; translucent controls remain, while the duplicate Game settings heading and stale resize geometry are removed. [1.1.0 release notes](docs/RELEASE-1.1.0.md) · [HUD controls](docs/HUD.md).

## Fixes and responsiveness improvements

The **1.0.3 release** simplifies the sidebar: Play, Mods, Modpacks and Features sit together, Account and Settings move to the bottom, and GitHub/update history use compact icons. Theme changes use one asynchronously captured image and a small dust layer instead of rewriting pixels every frame; slow frames simplify the effect and rapid clicks apply the latest choice. [1.0.3 release notes](docs/RELEASE-1.0.3.md).

Version **1.0.2** introduced the offline update log, publisher GitHub link and translucent in-game pause menu. [1.0.2 release notes](docs/RELEASE-1.0.2.md).

Version **1.0.1** introduced bounded HTTP transfers, safer staged replacements, client/asset cache verification, guarded feature toggles and smaller preview/metadata caches. [Security and resource review — 14 December 2026](docs/SECURITY-OPTIMIZATION-2026-12-14.md). The download buttons point to the published 1.4.1 packages after Windows, Linux and separate Nix FHS validation, packaged light/dark startup checks and uploaded asset-digest verification passed.

- **Zoom:** corrected the Minecraft 26.3 FOV/input path, prevented double zoom with Zoomify and removed Left Alt so Alt+Tab does not trigger zoom.
- **Inventory and chest input:** stopped physical Shift/Ctrl state from injecting sneak/sprint while screens are open; native Shift-click item transfer remains available.
- **Linux desktop behavior:** moved hover hints into the existing window for Hyprland, corrected minimized-window restoration and added Centuria application names/icons.
- **Skin responsiveness:** bounded background preparation, shared small preview assets, disk thumbnails and paused hidden-window animation reduce repeated work.
- **UI responsiveness:** secondary screens are created when first opened; catalog caching, background work and short interruptible transitions help keep navigation responsive.
- **Pack integrity and account handling:** staged imports, bounded paths, hash verification, cancellation/rollback and expanded credential redaction address documented failure cases.

[Read the detailed improvement record](docs/IMPROVEMENTS.md) for implementation notes, validation scope and remaining limitations. Historical startup measurements are available in the [Linux/Windows timing report](docs/LINUX-PERFORMANCE.md); they are not a controlled OS benchmark or a measured FPS claim.

## Report a problem

Use the [English bug report form](https://github.com/ErMuuuu/centuria-client/issues/new?template=bug-report.yml). Include the client version, operating system/distribution, Minecraft and loader versions, steps to reproduce, and the expected/actual result. Add only relevant **redacted** log excerpts or screenshots. Never publish tokens, account databases, device sign-in codes or entire private data folders. Check [known limitations and platform verification](#platforms-downloads-and-recommendations) before reporting compatibility issues.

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

## Arch Linux / CachyOS package

Build an installable `.pkg.tar.zst` from the current checkout:

```sh
sudo pacman -S --needed base-devel git jdk21-openjdk python
bash tools/build-arch.sh
sudo pacman -U packaging/arch/centuria-client-*.pkg.tar.zst
```

See [Arch packaging instructions](packaging/arch/README.md) for updates,
removal, credential storage requirements and package validation. Pull requests
are packaged by the Arch Linux workflow; its artifacts include the package
and namcap report.

For dependency setup, build, validation and installation in one step, run
`bash tools/install-arch-local.sh` as your regular user (sudo is requested for pacman).
