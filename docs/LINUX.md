# Centuria on Linux

Windows and Linux are first-class Centuria platforms. Conventional Linux desktops use the portable archive below; NixOS uses the [separate pinned compatibility package](NIXOS.md) included in the 1.4.1 release. Package architecture and native runtime requirements still apply. Public x86_64 packages are published alongside Windows in the [1.4.1 release](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.4.1). Extract the entire archive, then run:

```sh
bash ./Centuria-Client.sh
# Install application-menu/desktop shortcuts:
bash ./Install-Shortcuts.sh
```

The portable package includes Java. GTK 3, X11/XWayland, a working OpenGL driver, libsecret and an unlocked Secret Service provider enable remembered account sessions. Without them, a verified Microsoft session can stay in memory until the launcher closes; GTK 3, X11/XWayland and graphics drivers are still needed. Local validation uses CachyOS/Hyprland; release startup is also checked with Xvfb on an Ubuntu runner. Other distribution environments remain to be validated; this is not a claim that every distribution has already passed testing. Use the separate NixOS runtime on NixOS. ARM and 32-bit packages are not supplied.

## Application menu and dock

In builds with desktop integration, launching the full portable package registers the current user's application-menu entry automatically. `Install-Shortcuts.sh` also adds a desktop shortcut. The desktop-file ID and native GTK window class are both `CenturiaClient`; the icon uses the installed logo's absolute path to bypass stale theme caches. Search for **Centuria Client** in your application launcher and pin it using your desktop's menu. Source builds use `bash tools/install-linux-desktop.sh`. After moving the folder, start it once or rerun the helper. The 1.2.1 and earlier public archives require running their shortcut helper manually. Registration does not change accounts or game data. Development and isolated data-root launches skip automatic registration; `-Dcenturia.desktopIntegration=false` also disables it.

## Distribution compatibility

The portable archive is distribution-neutral rather than tied to an Arch package manager. It targets **x86_64 glibc-based Linux desktops** with GTK 3, X11/XWayland, OpenGL drivers, libsecret and a Secret Service provider. Ubuntu/Debian, Fedora, Arch/CachyOS, openSUSE and other distributions are within the intended distribution coverage when those runtime requirements are met. A desktop keyring must be running and unlocked for account storage.

**NixOS needs its [separate FHS runtime/package](NIXOS.md); the old 1.0.0 archive does not provide it.** Musl-only environments do not automatically run the bundled glibc runtime; they need a compatible runtime environment or a separate native build and have not been validated. This limitation must not be described as verified out-of-the-box support. Architecture and native-library requirements apply independently of the distribution name.

The verified environments are CachyOS/Hyprland locally and Ubuntu 22.04 under Xvfb in CI. Other distributions remain support targets rather than completed test results. No distribution-specific system settings are changed automatically.

## Build on CachyOS / Arch

```sh
sudo pacman -S --needed jdk21-openjdk libsecret gtk3 xorg-xwayland xdg-utils
./tools/build-linux.sh
./start-linux.sh
```

Microsoft sessions use libsecret/Secret Service without a plaintext fallback. Unlock the session keyring before sign-in. A compatible Secret Service provider is required; isolated native verification used GNOME Keyring, not the user's KWallet. Do not start conflicting providers. Windows DPAPI records are not portable to Linux; add the Microsoft account again.

JavaFX 21 uses XWayland in a Wayland session. Graphics drivers/OpenGL must be installed. Manual light/dark themes work; automatic Linux system-theme following currently defaults to dark. See [feature/performance limits](LINUX-PERFORMANCE.md).

The build script selects an existing JDK 21 or respects `JAVA_HOME`. Its default Gradle cache is project-local `.gradle-user-home`; first builds require internet. Libraries/natives and jlink/jpackage runtime layout follow the current platform. The launcher separately downloads/selects the game runtime required by each Minecraft version.

`start-linux.sh` chooses the newest suitable development/package output. The installed distribution is also runnable through `launcher/build/install/launcher/bin/launcher`. A standalone image is under `launcher/build/jpackage/Centuria Launcher/`; repeated packages preserve prior outputs in timestamped sibling directories. Keep the complete application directory together. This is an app-image directory, not the AppImage file format.

New user data is stored in `~/.centuria`, separate from shared `.minecraft`. Recognized existing installation paths remain in place. Microsoft application identity, entitlement and profile checks are unchanged. Deleting the portable application does not automatically delete worlds, packs or accounts.

## Historical checks

On 12 December 2026 the packaged runtime opened a real JavaFX window on CachyOS x86_64. Forty Linux/keyring checks, native selection and 131 synthetic authentication regressions passed. The native store used isolated D-Bus and temporary GNOME Keyring. Real-account sign-in/gameplay and KWallet were not part of that port check; later gameplay-specific scope is recorded in [zoom](ZOOM.md) and [inventory input](INVENTORY-INPUT.md).

App hover hints render inside the existing scene instead of separate JavaFX popup windows, avoiding broken Hyprland tooltips. The earlier local mouse check passed 15 cases. Global compositor settings were not changed. Minimized-window restoration is described in [the performance audit](LINUX-PERFORMANCE.md).

Local fixtures/reports under `verification/linux/` and related directories are excluded from public source. Running native checks must use synthetic credentials and an isolated keyring, not a real user's session store. Release CI validates package integrity and startup, not every driver, distribution, loader or mod combination.

References: [libsecret store](https://gnome.pages.gitlab.gnome.org/libsecret/func.password_storev_sync.html), [read](https://gnome.pages.gitlab.gnome.org/libsecret/func.password_lookupv_sync.html), [delete](https://gnome.pages.gitlab.gnome.org/libsecret/func.password_clearv_sync.html).

## Updating from 1.1.0 or earlier

Users of 1.1.0 or earlier should install 1.4.1 manually once. Versions 1.2.x already include the updater. Writable portable Windows/Linux app images can then use **Download and restart**. System-managed and separate NixOS FHS installations use manual/package-manager updates. Account sessions, settings, modpacks and worlds remain at the existing data root. See [updates and proxy](UPDATES-AND-PROXY.md).
