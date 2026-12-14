# Development improvements and fixes

This record describes work implemented in Centuria's development source, including earlier changes documented on 13 December 2026 and the documentation refresh on 14 December 2026. It is not a claim that every loader, Minecraft version, Linux distribution or mod combination has passed real gameplay testing. Source-only changes after the 1.0.0 build do not update its already published binaries.

## Security and resource update — 14 December 2026

The 1.0.1 candidate bounds complete HTTP transfers, validates cached client/assets before use, preserves prior files through staged verification, guards imported feature actions and limits image/metadata caches and queued work. OpenJFX is updated to 21.0.13.1 with matching notices/source. The local review passed 98 new checks plus existing account, import, cache, input and UI regressions. See the [review and component measurement](SECURITY-OPTIMIZATION-2026-12-14.md) for exact scope and limits. Published 1.0.0 downloads remain unchanged until a replacement release succeeds.

## Input and game menus

- **Zoom on C:** the Minecraft 26.3 camera projection and SDL key paths were corrected. Centuria avoids applying an extra FOV multiplier while Zoomify is actively zooming. Left Alt is excluded and legacy Alt bindings migrate to C, preserving Alt+Tab for window switching. The English feature description now matches that behavior. [Zoom implementation and historical checks](ZOOM.md).
- **Inventory/chest Shift-click:** open menus release Centuria's injected sneak/sprint state without suppressing native physical modifiers or container clicks. Toggle latches clear when a screen opens, and closing it with a held key does not create a new toggle press. Historical integrated-server checks confirmed item transfer and no injected sneaking in the checked configuration; this is not external-server anti-cheat certification. [Input fix](INVENTORY-INPUT.md).
- **Esc and child screens:** dark/gold panels cover the pause menu, options, Mod Menu, feature controls and related native screens. Original callbacks, focus, narration, slider values and save/quit behavior remain native. Incompatible render paths fall back to native screens. [Pause menu](PAUSE-MENU.md), [screen styling](ESC-UI.md).

## Linux and desktop integration

- Platform-specific JavaFX/native libraries, packaged runtimes, executable permissions, desktop shortcuts and `xdg-open` integration support Linux alongside Windows.
- Hover hints render inside the existing JavaFX scene instead of separate popup windows, addressing the observed Hyprland hint behavior. [Linux notes](LINUX.md).
- Minimized-window restoration remaps the owned Linux window when required, while respecting the restore-on-game-exit preference. [Window audit](LINUX-PERFORMANCE.md).
- Centuria application names and themed logos replace generic application/window branding; compatible existing data paths and settings remain reusable. [Source preparation](GITHUB-PREPARATION.md).
- Windows uses DPAPI; Linux uses libsecret/Secret Service for account credentials. The Linux archive currently requires an x86_64 glibc desktop and its documented native dependencies. The 1.0.1 candidate adds a separate [pinned NixOS FHS runtime](NIXOS.md), including fallback fonts and native/child-Java checks; a booted NixOS desktop remains to be tested. Manual light/dark selection works; automatic Linux system-theme following is not implemented.

## Skin Studio and resource use

- The account page provides a real 3D preview with rotation, zoom, optional animation, outer-layer controls and Classic/Slim models. Choosing a PNG remains local until the user confirms Apply for the named account.
- Saved accounts can prepare a skin/head/initial frame through a delayed, minimum-priority background worker. Only the newest queued account job is retained; anonymous profile/texture lookups do not refresh tokens or open the keyring. Generation checks prevent late jobs from restoring signed-out state or replacing a local draft. [Background preparation](LOADERS-AND-SKIN-WARMUP.md).
- Skin history stores paths, fingerprints, recovery PNGs and thumbnails on disk. It reads originals first, searches only bounded previously recorded directories for moved files, and otherwise uses a verified recovery copy. The service does not retain a full-image history cache in RAM; the active preview still uses normal rendering memory. Only a few visible thumbnails are loaded. Original user PNGs remain untouched. [Skin history](SKIN-HISTORY.md).
- Hidden/minimized previews stop animation; an idle preview does not continuously redraw. Prepared assets are bounded and reused. These changes reduce repeated work, without promising zero CPU use or instant rendering on every device.

## Navigation, packs and imports

- Secondary launcher screens are constructed on first navigation. Version/catalog caching, background work and bounded card rendering avoid unnecessary repeated work. Screen transitions and switch feedback are short and interruptible; reduced-motion settings are respected.
- Pack mod enable/disable controls preserve disabled files. Update/import operations use staging, integrity checks, cancellation and rollback paths rather than registering incomplete results.
- The suggested Fabulously Optimized preset uses a pinned upstream package with its own credits and license boundaries. It is obtained on the user's device; third-party mod binaries are not part of this source repository. [Preset behavior and checks](FABULOUSLY-OPTIMIZED.md).
- Launcher migration expanded beyond Modrinth to Prism/MultiMC/PolyMC, CurseForge, ATLauncher, Lunar, Badlion and compatible Minecraft profiles. Discovery is bounded, imports are user-selected independent copies, and source accounts/commands/proprietary client features are excluded. [Import behavior and limitations](LAUNCHER-MIGRATION.md).
- Loader badges preserve loader identity. Official Forge/NeoForge installers run in isolated directories with memory/time bounds; Quilt uses official metadata. Historical loaders use supported metadata or complete selected local inputs, with path/hash validation. This does not port Centuria's Fabric runtime to every loader. [Loader catalogue](LOADER-CATALOG.md).

## Accounts, privacy and publication

- Expanded redaction handles additional OAuth/Xbox/session/header formats, fragmented writes and long inputs. Sign-out prevents concurrent refresh/sign-in work from restoring removed local credentials. Same-user processes and installed mods remain a trust boundary. [Security review](TOKEN-SECURITY.md).
- Privacy controls allow skin-history recording to be disabled and require confirmation before clearing account-owned local skin data. Ordinary sign-out preserves reusable history. Default new-install Discord Rich Presence is off.
- Windows, conventional Linux and the new NixOS compatibility package share one release pipeline, with matching dependency sources, license notices and SHA-256 checksums. Public source excludes game files, accounts, credentials, test fixtures, caches and backups.

## Evidence and remaining limits

Historical local reports distinguish synthetic backend/UI checks, isolated native storage checks and scoped Linux Minecraft 26.3 gameplay. Windows and Linux packaged startup checks cover launcher opening in light/dark themes; they do not establish real-account gameplay on every device. Local verification harnesses and private/raw artifacts remain excluded from publication.

The [historical timing report](LINUX-PERFORMANCE.md) records native-window medians of 2.579 s for a Windows series and 1.769 s for a later Linux series, with different application/runtime revisions and uncontrolled cache/background conditions. Some individual Linux screens were slower. These numbers cannot establish an OS-only improvement percentage or an FPS gain.

The README screenshots are fresh captures of actual JavaFX screens with an isolated demo account, an empty example pack and original Centuria skin/artwork. They are not generated mockups, evidence of a real Microsoft sign-in, or screenshots from every supported operating system.
