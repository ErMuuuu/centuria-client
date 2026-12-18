# Centuria Client 1.3.0

Centuria Workshop brings a consistent in-game feature menu, Crosshair Studio, 15 symbolic HUD widgets and portable/server-specific profiles. Includes the previous updater, proxy, desktop integration and e4mc compatibility fixes. Shared game runtime: 1.10.0.

## Features

- Open **Right Shift** or **Esc → Client Features** for icon cards, search, categories, favorites, key assignment and smooth pixel scrolling. Native input and accessible controls remain in use; the original Minecraft title screen stays intact.
- Customize four crosshair shapes, color/RGB, length, gap, thickness, opacity, outline, center dot and sprint-responsive gap, with a live preview. Vanilla behavior remains available.
- Arrange 15 HUD widgets: FPS, CPS, ping, keystrokes, coordinates, direction, armor, held item, effects, clock, session, memory, speed, biome and item count. Type-specific colored symbols, rounded surfaces and separate effect timers replace plain text boxes. Existing positions/settings are preserved; new widgets start disabled.
- Shift-select and drag groups, align to edges/center/other widgets, snap to a grid, move with arrow keys and undo/redo the last 50 edits. Scale, opacity, background and text appearance remain configurable.
- Save/import/export local profiles and editable presets. Optionally link a profile to an exact multiplayer hostname/port; apply once on join and restore the previous setup on disconnect. A local return checkpoint recovers that setup after an interrupted game. Shared profiles exclude account data, server addresses, worlds, mods and proxy settings.
- Secure session persistence is optional: a successfully verified Microsoft account can play using launcher memory when libsecret/Secret Service or DPAPI is unavailable. The UI marks temporary sessions and requires signing in again after a full launcher exit. Secure storage is preferred; no plaintext credential file or offline-account launch is introduced. Account Manager labels are corrected throughout the interface.
- Optional launcher integrations resolve compatible versions of Xaero maps, Simple Voice Chat, ReplayMod, Shulker Box Tooltip, Chat Heads, AppleSkin and ItemPhysic Lite. They download only when selected, retain their own requirements/settings/licenses and are not bundled game mods. Voice requires server support and uses UDP separately from the TCP game proxy.
- Pause branding draws Centuria's white logo and wordmark, with proportional artwork sampling and a drawn fallback.

## Updating

**From 1.2.x:** close Minecraft and use **Download and restart** in a writable portable Windows/Linux installation, then reopen the game. Accounts, modpacks, profiles, skins, settings and worlds stay at the current data root.

**From 1.1.0 or earlier:** install the full current package manually once. Separate NixOS FHS and system-managed installations use manual/package-manager updates. Extract the entire package to a permanent location and rerun shortcut installation after moving it. A temporary Microsoft session requires a new sign-in after closing the launcher; an available, unlocked keyring/DPAPI store remembers sessions normally.

## Verification and scope

Local isolated Minecraft 1.21.1 and 26.3 sessions exercised native feature/settings controls, sliders, scroll hit areas, HUD data/equipment/effect identities, editor movement/history and visible white pause branding. A loopback-only multiplayer server exercised automatic profile application, reconnect/unlink, no repeated overrides, return restoration and forced-exit recovery in a fresh JVM. Synthetic authentication tests covered unavailable storage, official-account/ownership gates, per-launch refresh and revocation races; no real account was used in automated tests.

Publication requires matching Windows/Linux package provenance, native updater/data-preservation checks, credential/desktop integration regressions, packaged light/dark startup, separate pinned Nix FHS runtime validation and uploaded SHA-256 digest verification. Native Windows gameplay and a booted NixOS desktop/GPU/game session are not certified by these checks. The modern Workshop/HUD runtime is Fabric-specific; the 1.8.9 adapter retains its legacy feature screen. Optional-mod availability does not establish that every combination was gameplay-tested.

Windows, Linux and separate NixOS x86_64 packages include Java. Matching dependency sources and SHA256SUMS.txt accompany the release. Windows builds are unsigned. Personal account data, downloaded Minecraft/game files, logs and local verification fixtures are excluded.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
