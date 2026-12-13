# Centuria Client

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="launcher/src/main/resources/images/centuria-logo-dark.png">
  <img alt="Centuria Client" src="launcher/src/main/resources/images/centuria-logo-light.png" width="160">
</picture>

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**

Independent Minecraft: Java Edition launcher/client, in development.
Publisher and maintainer: **Er_Mu1**. Support/contact: **erimu5460@gmail.com**.

Originally created by **Er_Mu1**. Centuria's original code and assets are open source under the [MIT license](LICENSE). You may use, modify, redistribute and sell them; retain the license and copyright notice. No additional permission or payment to the author is required. Third-party components retain their own licenses.

**Resmi bir Minecraft ürünü değildir. Mojang veya Microsoft tarafından onaylanmamıştır ve onlarla bağlantılı değildir.**

- [Privacy / Gizlilik](docs/legal/PRIVACY.md)
- [Terms / Kullanım koşulları](docs/legal/TERMS.md)
- [MIT license — original Centuria code/assets](LICENSE)
- [Third-party licenses and notices](launcher/src/legal/THIRD-PARTY-NOTICES.txt)
- [Publisher tasks before a public application release](docs/PUBLISHING.md)

## Implemented in the development client

- Microsoft account sign-in using the device-code flow, Java Edition entitlement checks and operating-system secure session storage.
- Modrinth mod browsing, modpack management and one-time local imports from supported launchers.
- Multiple loader/install paths, including Fabric, Forge, NeoForge and Quilt; supported combinations vary.
- 3D skin preview, confirmed uploads, disk-backed history and account-specific privacy controls.
- In-game zoom and other client features where supported, plus themed menus and interface animations.
- Light/dark/system themes and optional Discord Rich Presence, disabled by default for new installations.

This repository contains the source code and build instructions. It does not include Minecraft game files or private account data. Windows development downloads are published separately in [Releases](https://github.com/ErMuuuu/centuria-client/releases), with a bundled Java runtime, matching dependency sources and checksums. The client remains in development.

## Development

Use JDK 21 and the pinned Gradle wrapper. Dependencies are downloaded on the first build.

```sh
chmod +x gradlew start-dev.sh start-linux.sh tools/*.sh
./gradlew :launcher:installDist
./start-dev.sh
```

Windows build/download instructions are in [docs/WINDOWS.md](docs/WINDOWS.md); use `gradlew.bat :launcher:installDist` and `start-windows.cmd` for development. Linux/CachyOS setup is described in [docs/LINUX.md](docs/LINUX.md). No Minecraft purchase, account, access token or private game data is included in the source. Playing requires the user's valid Java Edition entitlement and Microsoft sign-in.

Minecraft game files are obtained on the user's device from authorized sources; do not attach game JARs, game asset caches or modded game distributions to this repository's releases. Original Centuria mods are built from source. Third-party dependencies and the optional Fabulously Optimized preset retain their own licenses and credits. MIT does not relicense them.

The fallback mannequin and abstract home artwork are original procedural assets, reproducible with `python3 tools/generate-original-assets.py`. Installed game artwork can be displayed locally; it is not bundled as fallback artwork. The supplied Centuria logo is separate from Minecraft/Microsoft branding.

## Data and privacy controls

Account sessions use the operating system's secure credential store. The app provides its privacy notice, terms and licenses through **Legal & privacy** and **Settings → Privacy**. Skin history recording can be disabled. History clearing and account/local-skin removal require confirmation and never delete original user PNGs, worlds or modpacks.

Game data, caches, verification files, release archives, credentials and local backups are excluded by `.gitignore`; see [GitHub source preparation](docs/GITHUB-PREPARATION.md). This repository's developer tests use synthetic accounts; never commit real credentials. Large/private local backup material must not be uploaded separately.

The current development version supports multiple loader/install paths. Not every loader/version/mod combination has been tested in a real game session. No measured FPS gain or endorsement is claimed. See the documentation for [loaders](docs/LOADER-CATALOG.md), [skin history](docs/SKIN-HISTORY.md) and the [optional preset](docs/FABULOUSLY-OPTIMIZED.md).
