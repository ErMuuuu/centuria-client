# Centuria Client 1.3.1

Fixes the recommended game-memory setting staying at the same 4 GiB maximum after a RAM upgrade. Includes all 1.3.0 Workshop, HUD, profile and account improvements.

- Base automatic memory on roughly **25% of total system RAM**, rounded to the nearest 512 MiB slider step. Examples: 16 GiB → 4 GiB, 32 GiB → 8 GiB, 64 GiB → 16 GiB. OS-reserved memory and rounding can affect the displayed amount.
- Recalculate automatic allocation when loading the launcher and immediately before each Minecraft launch. Launch-time calculation uses a fresh immutable heap pair without changing JavaFX properties from a worker thread.
- Preserve existing manual selections and legacy settings files. New installations start with automatic memory; **Use recommended memory** enables it for existing installations.
- Keep the initial heap at 1 GiB. The maximum is a growth ceiling, not an immediate reservation. Leave at least 2 GiB for the OS on machines with at least 3 GiB; the existing 1 GiB minimum applies to very small or unknown-memory systems.
- Show the proportional policy and detected memory in Settings.

## Updating

Close Minecraft and choose **Download and restart** in a writable portable Windows/Linux installation, then reopen the game. Accounts, sessions, modpacks, profiles, settings, skins and worlds remain at their current data root. Separate NixOS FHS and system-managed installations use manual/package-manager updates. Users of 1.1.0 or earlier should install the full current package manually once.

If you previously chose RAM manually, select **Settings → Performance → Use recommended memory** to enable the new calculation. More heap is not a measured FPS improvement; use the manual setting when a particular pack requires it.

## Verification and packages

6,137 local policy/settings checks passed across multiple capacities, OS headroom, rounding, hardware upgrades, restart/reload, launch-time recalculation and manual/legacy preservation. Native JavaFX checks confirmed a simulated 32 GiB machine displays 8 GiB and that manual editing and the recommendation button stay synchronized. Existing authentication, bridge and updater/data-preservation checks passed.

Publication requires Windows/Linux build/regression tests, native updater/data preservation, desktop registration and packaged light/dark startup; separate pinned Nix FHS validation; matching commit/version provenance; and uploaded SHA-256 digest verification. These checks do not certify every GPU, desktop, Minecraft version or mod combination.

Windows, Linux and separate NixOS x86_64 packages include Java. Matching dependency sources and SHA256SUMS.txt accompany the release. Windows builds are unsigned. Personal account data, Minecraft/game files, logs and local test fixtures are excluded.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
