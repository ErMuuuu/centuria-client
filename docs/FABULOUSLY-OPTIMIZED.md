# Centuria Performance preset

The preset installs the complete client content of the pinned upstream **Fabulously Optimized 15.0.0-beta.6** release for Minecraft **26.3**, using Fabric Loader **0.20.1**. This upstream release is a beta. Centuria is independent and is not a launcher published by the FO team.

Pinned source: [Modrinth release](https://modrinth.com/modpack/fabulously-optimized/version/2th14sUv), [upstream project](https://modrinth.com/modpack/fabulously-optimized). The catalogue manifest is `launcher/src/main/resources/presets/performance.json`.

## Contents and installation

The release contains 48 original mod JARs, including Sodium, Lithium, Iris, FerriteCore, Fabric API and Zoomify; indexed Chat Reporting Helper and Sodium Translations resource packs; and 50 original override files covering Mod Menu Helper, upstream defaults, menu descriptions and Crash Assistant configuration. Versions stay matched to the upstream release rather than being independently upgraded. For example, its Lithium 0.26.4 replaces the earlier Centuria-pinned 0.26.6 during a complete upgrade.

Open **Modpacks → Centuria Performance** to prepare the preset. Unopened suggestions are not offered in the Play selector. No preset mods are downloaded during application startup. The first activation requires internet access.

Legacy single-Lithium suggestions are upgraded through `presetRevision`. Only the exact old pinned/hash-verified Lithium file is automatically replaced. A disabled Lithium remains disabled after upgrading, and later user-disabled mods are not re-enabled by repeatedly reinstalling the preset. Worlds and unrelated files remain intact. Conflicting user settings/mod versions are reported rather than silently overwritten.

Downloads are prepared in a staging directory. Failed download, verification or save operations roll back new files and preserve the previous pack/readiness state. The upstream archive SHA-512 and each indexed file's size and SHA-1/SHA-512 are verified. Original overrides are extracted unchanged. These third-party preset mods are downloaded on demand, not bundled into the launcher JAR.

## Historical validation

On 12 December 2026, 38 checks passed for complete installation, exact file comparison, upgrades, disabled-state preservation, conflicts, corrupt downloads and rollback after save failure. Nine JavaFX checks also passed for the preset's Play/grid flow. No real-account game session or FPS measurement was performed for that preset-installation review.

Fixtures, downloaded JARs and reports under `verification/fabulously-optimized/` are local and excluded from Git. Separate later gameplay/input checks have the scope described in [zoom](ZOOM.md) and [inventory input](INVENTORY-INPUT.md).
