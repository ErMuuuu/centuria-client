# Windows x64

## Download

Windows portable releases are published in the same repository's [Releases](https://github.com/ErMuuuu/centuria-client/releases). Download `Centuria-Client-1.3.1-windows-x86_64.zip`, extract the whole archive, and run `Start-Centuria.cmd` or `app/Centuria Launcher.exe`. Keep the complete app folder together. Java is bundled; no administrator privileges are needed. Windows 10/11 x64 is the target. These development builds are unsigned.

The light/dark logos, Windows title bar and application icon use the same Centuria artwork as the Linux build. Installed launcher imports follow Windows application-data paths. Game runtimes are downloaded for the current operating system as needed. Minecraft requires the user's own licensed Microsoft account and internet access for initial downloads.

## Start menu and taskbar

In builds with desktop integration, the first portable launch registers **Centuria Client** in the current user's Start menu. Run `Install-Shortcuts.cmd` to add both Start menu and desktop shortcuts; pin the Start menu shortcut to the taskbar. No administrator privileges are required. The shortcut and native process share `CenturiaClient` as their AppUserModelID, so Windows can group the running window with its pinned shortcut. Keep the extracted folder in a permanent location; run the helper again after moving it. The 1.2.1 and earlier public ZIPs predate this change.

## Build from source

Install a 64-bit **JDK 21**, set `JAVA_HOME`, then run from the repository root:

```powershell
.\gradlew.bat :launcher:installDist --configure-on-demand
.\start-windows.cmd
```

For a portable app image with an included Java runtime:

```powershell
.\tools\build-windows.ps1 -Version 1.3.1
```

The executable is under `launcher/build/jpackage/Centuria Launcher/`. Repeated builds preserve older app images in timestamped sibling directories. An EXE installer is optional (`:launcher:jpackageInstaller`, WiX 3 required); the published ZIP uses an app image and does not require WiX.

## Release automation

[Windows build and release](https://github.com/ErMuuuu/centuria-client/actions/workflows/windows.yml) runs on pushes to `main`. It builds on a clean Windows runner, validates the exact packaged libraries/artwork/legal files, checks that the launcher window opens in both themes with isolated synthetic data, and uploads the portable ZIP, matching dependency source archives and SHA-256 sums. The shared `release.yml` workflow publishes Windows, Linux and the separate NixOS package together after all three platform jobs pass. The standalone workflow builds Windows artifacts without creating separate platform releases. A failed build never publishes a binary release.

The source archives are served alongside the binaries for the unmodified Temurin runtime, OpenJFX and MinecraftAuth. Their build scripts and license files remain in the source archives. Library JARs remain separate and replaceable. Runtime notices remain under `app/runtime/legal/` and application notices under `app/licenses/`. Neither the application ZIP nor the source repository includes downloaded Minecraft/game data, real credentials, verification output or local backups.

CI checks package integrity, native self-update/restart with synthetic user-data preservation, proxy/update regressions, Windows DPAPI and launcher startup. It does not use a real Microsoft account, start a Minecraft world or verify every GPU, Windows installation, mod or loader combination. Report such issues with a reviewed, redacted log.

## Updating from 1.1.0 or earlier

Users of 1.1.0 or earlier should install 1.3.1 manually once. Versions 1.2.x already include the updater. Writable portable Windows/Linux app images can then use **Download and restart**. System-managed and separate NixOS FHS installations use manual/package-manager updates. Account sessions, settings, modpacks and worlds remain at the existing data root. See [updates and proxy](UPDATES-AND-PROXY.md).
