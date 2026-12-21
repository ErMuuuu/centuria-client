# Centuria Client 1.3.2

Improves in-game custom crosshair visibility and makes the Crosshair Studio enable state explicit. Includes all 1.3.1 proportional memory, Workshop, HUD and profile improvements. Shared feature runtime: 1.10.1.

- Draw the custom crosshair inside Minecraft’s own crosshair render/extraction entry point instead of hiding vanilla in one hook and drawing the replacement later in the general HUD pass. Other HUD widget failures can no longer prevent the replacement from being drawn.
- Suppress vanilla only after custom drawing succeeds. Missing graphics adapters, invalid dimensions and drawing failures retain Minecraft’s crosshair path. Crosshair drawing does not depend on font/text rendering.
- Use the drawing context’s GUI dimensions, with a window-dimension fallback, so the crosshair remains centered at different GUI scales.
- Rename the Studio switch to **Show in game / Oyunda göster**. A disabled preview clearly says it is a preview only. Existing disabled settings stay disabled; editing the preview does not silently enable the feature.
- Respect the HUD-owned F1 visibility state in Minecraft 26.3, alongside older options-based HUD visibility.
- Preserve first-person, HUD-hidden, spectator and screen visibility rules. Keep existing shapes, color, opacity, outline and dynamic settings.

## Using the crosshair

Open **Right Shift → Crosshair → Show in game: On** (or the Custom crosshair card’s enable switch), then return to first-person gameplay. The editor can preview a shape even while gameplay drawing is disabled. F1, third-person and open menus intentionally hide the custom crosshair.

## Updating

Close Minecraft, choose **Download and restart** in a writable portable Windows/Linux installation, and reopen the game. Accounts, sessions, modpacks, profiles, settings, skins and worlds remain in their existing data directory. NixOS FHS and system-managed installations use manual/package-manager updates.

## Verification

Executable bytecode regression tests cover the named, intermediary and official crosshair entry points, all four shapes, configured color and positioning, missing/throwing graphics adapters, font independence, a failing HUD text renderer and vanilla fallback. The replacement-in-its-own-entry-point assertion fails against the previous 1.3.1 runtime and passes with this change.

Native isolated Minecraft 1.21.1 and Minecraft 26.3 fixtures check actual colored pixels at the screen center for all four shapes and verify disabled, third-person, F1 and pause visibility. The 26.3 fixture includes the existing performance mods and e4mc. These checks use synthetic test identities and isolated fixture worlds, not real Microsoft sessions or user worlds.

Release publication additionally requires Windows/Linux build and regression checks, native updater/data preservation, packaged light/dark startup, pinned NixOS packaging and uploaded SHA-256 verification. These do not establish support for every Minecraft version, modpack or GPU.

Windows, Linux and separate NixOS x86_64 packages include Java. Matching dependency sources and SHA256SUMS.txt accompany the release. Windows builds are unsigned.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
