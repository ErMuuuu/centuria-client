# Windows x64

## Download

Windows development previews are published in the same repository's [Releases](https://github.com/ErMuuuu/centuria-client/releases). Download `Centuria-Client-1.0.0-windows-x86_64.zip`, extract the whole archive, and run `Start-Centuria.cmd` or `app/Centuria Launcher.exe`. Keep the complete app folder together. Java is bundled; no administrator privileges are needed. Windows 10/11 x64 is the target. These development builds are unsigned.

Windows kullanıcıları ZIP dosyasını tamamen çıkardıktan sonra `Start-Centuria.cmd` veya `app/Centuria Launcher.exe` ile açabilir. Java paket içindedir. Kullanıcı verileri `%APPDATA%/.centuria` altında, oturumlar mevcut Windows kullanıcısına bağlı DPAPI şifrelemesiyle saklanır. Uygulama klasörünü kaldırmak oyun verilerini silmez.

The light/dark logos, Windows title bar and application icon use the same Centuria artwork as the Linux build. Installed launcher imports follow Windows application-data paths. Game runtimes are downloaded for the current operating system as needed. Minecraft requires the user's own licensed Microsoft account and internet access for initial downloads.

## Build from source

Install a 64-bit **JDK 21**, set `JAVA_HOME`, then run from the repository root:

```powershell
.\gradlew.bat :launcher:installDist --configure-on-demand
.\start-windows.cmd
```

For a portable app image with an included Java runtime:

```powershell
.\tools\build-windows.ps1 -Version 1.0.0
```

The executable is under `launcher/build/jpackage/Centuria Launcher/`. Repeated builds preserve older app images in timestamped sibling directories. An EXE installer is optional (`:launcher:jpackageInstaller`, WiX 3 required); the published ZIP uses an app image and does not require WiX.

## Release automation

[Windows build and release](https://github.com/ErMuuuu/centuria-client/actions/workflows/windows.yml) runs on pushes to `main`. It builds on a clean Windows runner, validates the exact packaged libraries/artwork/legal files, checks that the launcher window opens in both themes with isolated synthetic data, and uploads the portable ZIP, matching dependency source archives and SHA-256 sums. Select **Run workflow → publish** to publish a development prerelease after all checks pass. A failed build never publishes a binary release.

The source archives are served alongside the binaries for the unmodified Temurin runtime, OpenJFX and MinecraftAuth. Their build scripts and license files remain in the source archives. Library JARs remain separate and replaceable. Runtime notices remain under `app/runtime/legal/` and application notices under `app/licenses/`. Neither the application ZIP nor the source repository includes downloaded Minecraft/game data, real credentials, verification output or local backups.

CI checks package integrity and launcher startup. It does not use a real Microsoft account, start a Minecraft world or verify every GPU, Windows installation, mod or loader combination. Report such issues with a reviewed, redacted log.
