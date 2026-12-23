# Centuria Client 1.4.0

## Help, recovery and clearer feedback

- **Help & recovery** checks launcher Java, selected-account/session mode, RAM allocation, disk space, Centuria settings and basic Fabric JAR metadata. The console offers this screen after a failed launch and shows hints for recognizable memory, Java, mod-resolution and graphics errors.
- **Local settings history:** keep up to ten snapshots per Centuria HUD, crosshair, feature, Workshop and profile settings file. Create a snapshot or restore a selected version while the pack is stopped; the current state is preserved for undo. Accounts, worlds and installed mods are outside this history.
- **Private diagnostic summary:** export fixed result codes and counts without raw logs, account details, local paths or server addresses. Nothing is uploaded automatically.
- **In-game notifications:** short confirmations for saved feature changes, crosshair visibility and applied profiles. A failed feature save leaves the active toggle unchanged.

The Fabric audit is a bounded metadata check, not a full dependency solver. It does not block launch or remove files. See [recovery documentation](https://github.com/ErMuuuu/centuria-client/blob/main/docs/RECOVERY.md) for limits.

## Packages and updating

Windows x64, Linux x86_64 and NixOS x86_64 archives include Java. Existing users can use **Download & restart** when the launcher offers 1.4.0. Portable installations can also extract the new package separately. Keep the existing Centuria data directory to retain accounts, packs and worlds.

Windows packages remain unsigned. NixOS uses its separate runtime archive. `SHA256SUMS.txt` and matching dependency sources accompany the release.

## Validation

The release workflow requires launcher/runtime regressions, native Windows/Linux updater and data-preservation checks, desktop integration, packaged light/dark startup, and NixOS runtime checks before publication. New regression coverage exercises bounded backup retention, restoration/undo, corrupt and oversized files, metadata audits, diagnostic privacy, notification timing/layout and transactional feature saves. Local Linux checks also exercise the real recovery UI in both themes and Minecraft 1.21.1/26.3 rendering with isolated test data. In both game versions, notifications rendered, feature saves created history, and all four crosshair shapes plus disabled/third-person/F1/pause visibility checks passed.

Successful CI does not establish compatibility with every modpack, graphics driver or desktop. Real-account sign-in and consumer Windows gameplay are not part of CI.
