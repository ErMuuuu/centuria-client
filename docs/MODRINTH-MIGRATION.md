# One-time Modrinth App imports

This document records the original Modrinth importer. Current support extends to additional launchers and loader types: see [multi-launcher imports](LAUNCHER-MIGRATION.md). The initial Fabric-only limitation below is historical, not the current loader catalogue.

Centuria discovers standard Modrinth data folders and presents newly found packs for selection. Selected packs are copied into independent Centuria packs, with no subsequent synchronization, source modification, move or deletion. A custom Modrinth root containing `app.db` and `profiles` can be selected; selecting `profiles` resolves its parent root.

The reader supports legacy `profile.json`, the SQLite `profiles` table, and newer `instances`/`instance_content_sets`, selecting each instance's applied content set. Known Linux XDG/Theseus/Flatpak, Windows APPDATA and macOS Application Support locations are inspected. See [Modrinth's folder documentation](https://support.modrinth.com/en/articles/8797641-modrinth-app-storage-folder-location). Unresolved custom locations require manual selection.

The first implementation accepted Fabric and displayed other loaders as disabled with an explanation. Later loader work added Forge, NeoForge, Quilt and Vanilla without silently changing a profile's loader. The local Modrinth database was readable but contained no installed profile during the original review; copies were tested with synthetic profiles rather than real user worlds.

## Copy allowlist

Directories: `mods`, `config`, `defaultconfigs`, `saves`, `resourcepacks`, `shaderpacks`, `screenshots`, `datapacks`, `schematics`, `kubejs`, `scripts`, `patchouli_books`, `journeymap`, `xaerominimap`, `xaeroworldmap`, `voxelmap`.

Root files: `options.txt`, `optionsof.txt`, `optionsshaders.txt`, `servers.dat`, `servers.dat_old`, `hotbar.nbt`, `icon.png`, `instance.png`.

Other custom pack files, account tables, application databases, launch commands/JVM arguments, private environment variables, Java paths, profile metadata and root account/log files are excluded. Mod configuration contents are copied unchanged. Shared Minecraft/Java libraries are resolved by Centuria during normal startup.

## Data protection

SQLite uses `mode=ro` and `query_only=ON`, including current WAL state, and queries only explicit profile fields. Incomplete/versionless profiles, escaping paths, invalid versions, symlinks and special files are rejected. Existing `session.lock` files are checked with read-only shared locks; importing an open world stops and requires Minecraft to be closed.

Files are staged as real byte copies. File identity/size/mtime, SHA-256, final file lists and profile versions are checked before registration; changing sources abort the pack. This is not complete isolation against malicious same-user processes. Limits are 100 GiB and 250,000 files.

Name suffixes avoid overwriting existing packs. A path-derived SHA-256 `importSourceId` prevents duplicate imports without storing secrets. Work runs in the background; registration/UI updates run on the FX thread. Failure/cancellation cleans only incomplete staging while preserving completed packs. Seen IDs in `modrinth-migration-seen.txt` suppress repeated startup prompts; manual rescans can show declined packs again and allow a removed pack to be reimported.

## Historical validation — 13 December 2026

34 backend checks passed for all three schemas, WAL preservation, copies/independence, duplicates/collisions, world locking, links, concurrent changes, corrupt data, paths and cancellation. Twelve JavaFX checks covered selection, unsupported loaders, custom roots, results, first presentation and the real Modpacks action. Linux native SQLite, 49 redaction and 39 synthetic authentication regressions also passed. A Hyprland resize emitted a GTK `height > 0` warning without a JavaFX exception or failed checks.

Reports and previews under `verification/modrinth-migration/` are local and excluded from public source. Windows/macOS native import execution was not part of that review. SQLite JDBC 3.51.3.0 is pinned in Gradle locking.

Schema references: [original profiles](https://github.com/modrinth/code/blob/main/packages/app-lib/migrations/20240711194701_init.sql), [instances and content sets](https://github.com/modrinth/code/blob/main/packages/app-lib/migrations/20260611120000_instances-content-foundation.sql).

## Shared Modrinth options

Modrinth App can link root options files, server lists and hotbar data to its
`synced-options` store. Imports materialize these files as independent copies
when their resolved target is a regular file inside the same app root's
`synced-options` directory. Other symlinks, including nested mod/config links
and targets outside that store, remain rejected. Source snapshots track the
resolved target and its file attributes to detect changes during import.

A standalone regression fixture is available at
`tools/tests/ModrinthSyncedOptionsCheck.java`. After building the launcher,
run it with JDK 21 and the launcher runtime classpath:

```sh
java -cp 'launcher/build/install/launcher/lib/*' tools/tests/ModrinthSyncedOptionsCheck.java
```
