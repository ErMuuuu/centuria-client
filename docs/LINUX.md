# Centuria on Linux / CachyOS

The Linux port preserves the Windows code path. Public x86_64 packages are published alongside Windows in the [1.0.0 release](https://github.com/ErMuuuu/centuria-client/releases/tag/v1.0.0). Extract the entire archive, then run:

```sh
bash ./Centuria-Client.sh
# Optional application-menu/desktop shortcuts:
bash ./Install-Shortcuts.sh
```

The portable package includes Java. GTK 3, X11/XWayland, a working OpenGL driver, libsecret and a running Secret Service provider are system dependencies. Local validation uses CachyOS/Hyprland; release startup is also checked with Xvfb on an Ubuntu runner. Other distributions, ARM and 32-bit systems are not certified.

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
