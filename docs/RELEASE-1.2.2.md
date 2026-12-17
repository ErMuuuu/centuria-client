# Centuria Client 1.2.2

Fixes application-menu registration and taskbar branding for portable Windows/Linux installations. Includes the 1.2.1 e4mc startup fix (game runtime 1.9.1).

- Register **Centuria Client** in the current user's application menu on first portable launch, without administrator rights. Background registration refreshes the shortcut after moving the folder; game/account data is untouched.
- On Windows, match the process and Start menu shortcut with the stable `CenturiaClient` AppUserModelID. Use the packaged executable's icon. Run `Install-Shortcuts.cmd` for a desktop shortcut too; pin the Start menu shortcut to the taskbar.
- On Linux, match the `CenturiaClient.desktop` entry to the GTK window class and reference the installed logo directly, avoiding stale icon-theme caches. Run `bash ./Install-Shortcuts.sh` for a desktop shortcut too.
- Verify native Windows process identity, shortcut target/icon/AppID and repeated registration. Verify Linux registration with an isolated HOME/XDG root, unusual folder names and a real desktop-entry launch.

## Updating

**From 1.2.0 or 1.2.1:** close Minecraft and use **Download and restart** in a writable portable Windows/Linux launcher. Then reopen Minecraft. Existing account sessions, modpacks, settings, skins and worlds stay at their current data root.

**From 1.1.0 or earlier:** install the full current package manually once. System-managed and separate NixOS FHS installations use manual/package-manager updates. Keep portable folders in a permanent location and rerun shortcut installation after moving them. Existing pinned shortcuts from older versions may need to be unpinned and pinned again from the new menu entry.

Automatic registration is limited to complete portable packages. Development runs and isolated data-root launches skip it; `-Dcenturia.desktopIntegration=false` disables it. The helpers remain available for manual installation. No global desktop preferences or taskbar pins are changed automatically.

## Verification and downloads

Publication requires Windows/Linux build and regression checks, native update/restart with synthetic data preservation, shortcut checks and packaged light/dark startup; separate pinned Nix FHS validation; common commit/version metadata; and uploaded SHA-256 asset-digest verification. Linux GTK window-class matching was also checked locally on CachyOS/Hyprland. These checks do not certify every desktop, Windows installation, GPU or Minecraft/mod combination.

Windows, Linux and separate NixOS x86_64 packages include Java. Matching dependency sources and `SHA256SUMS.txt` accompany the release. Windows builds are unsigned. No personal account data, game files, logs or local fixtures are shipped.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
