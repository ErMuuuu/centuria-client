# Importing packs from other launchers

Centuria scans known launcher locations at startup, lists discovered packs with their source application, and copies only the packs the user selects. Imports happen once and remain independent: later source changes are not synchronized. Source files are never silently moved, deleted or modified. Rescan through **Modpacks → Import from other clients**; custom roots/instance/profile directories can be selected manually.

See [loader identities and launch paths](LOADER-CATALOG.md) and [loader/skin preparation](LOADERS-AND-SKIN-WARMUP.md).

| Source | Recognized metadata and game directories |
| --- | --- |
| Modrinth App | Legacy `profile.json`, SQLite `profiles`, and `instances`/`instance_content_sets` |
| Prism / MultiMC / PolyMC | `mmc-pack.json`, `instance.cfg`, `minecraft` or `.minecraft` |
| CurseForge | `Instances/*/minecraftinstance.json`, or an installed pack with `manifest.json` |
| ATLauncher | `instances/*/instance.json`, including inherited game and loader versions |
| Lunar Client | Profile-only columns in `.lunarclient/db/profiles.db`, `profiles/<path>` and local Minecraft version definitions |
| Badlion Client | Standard Minecraft version/profile data in its shared game folder; `BLClient-Mod-Profiles` identifies the source |
| Minecraft / compatible launchers | `launcher_profiles.json`, `versions/<id>/<id>.json` and explicitly configured `gameDir` |

Fabric, Forge, NeoForge, Quilt and Vanilla types are preserved. Unknown loader types are disabled rather than guessed or silently converted. Vanilla does not run Fabric resolution/compatibility/runtime installation. Centuria's custom in-game features require its Fabric runtime. Other loaders retain their own mods.

This is not universal launcher compatibility. Lunar/Badlion proprietary HUD, cosmetics and closed client features are not converted. Lunar Fabric versions require a recognized loader field or local library definition; unknown versions are not guessed. Missing Badlion Minecraft version metadata can prevent automatic import.

## Discovery and safety

Discovery inspects bounded known XDG, APPDATA, Application Support, hidden Lunar/Badlion and supported Flatpak locations, including Prism's configured `InstanceDir`. It does not scan the whole disk. SQLite uses read-only/query-only access. Lunar queries only profile identity/path/name/type/game/loader fields, never accounts, tokens or JVM arguments.

The standard Minecraft reader consumes only the `profiles` section and skips other JSON sections, including `authenticationDatabase`. Source launch commands, JVM wrappers and environment variables are never executed. Existing Modrinth import/seen identities remain valid; shared game-directory/version discoveries are deduplicated. Corrupt siblings do not hide healthy profiles; symlinked profiles are not automatically followed.

Copying uses the [Modrinth import allowlist](MODRINTH-MIGRATION.md), world locks, SHA-256 checks, source-change detection, staging and cancellation. Account databases and proprietary client settings are excluded; ordinary mod `config` files are copied unchanged. Name collisions create separate names and leave existing packs untouched.

## Historical validation — 13 December 2026

38 multi-launcher and four Vanilla-selection checks passed using synthetic Prism, MultiMC, CurseForge, ATLauncher, Lunar SQLite/Fabric and Badlion fixtures. They covered independent world/mod/settings copies, unchanged source databases, account/command exclusion, paths, deduplication, corrupt siblings and persistent identities. The 34 Modrinth regressions, 49 log-redaction checks and 39 synthetic authentication checks also passed.

Fifteen JavaFX checks covered source labels, Lunar/Badlion limitations, Vanilla information, first presentation, import, cancellation and the real menu action in dark/Turkish and light/English configurations. Local evidence remains in ignored `verification/launcher-migration/` and `verification/modrinth-migration/` directories.

Lunar, Badlion and Prism were not installed on that device. Their real-account/native gameplay flows were not exercised; metadata/copy behavior used fixtures. Windows/macOS import execution was not part of that Linux review. Later Windows release startup checks do not change this import-specific limit.

References: [Prism data locations](https://prismlauncher.org/wiki/getting-started/data-location/), [Lunar profiles](https://support.lunarclient.com/solutions/how-to-create-a-lunar-client-profile), [ATLauncher metadata](https://github.com/ATLauncher/ATLauncher/blob/master/src/main/java/com/atlauncher/data/InstanceLauncher.java), [Badlion profiles](https://www.badlion.net/wiki/how-to-convert-mod-profiles).
