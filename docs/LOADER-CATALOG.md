# Loader identities and launch paths

One catalogue holds Modrinth's client-loader identities. Colored vector badges appear on cards, details, download confirmations, target-pack selectors, import screens and new-pack choices. Browsing a different loader does not make the selected pack compatible; Minecraft/loader compatibility is resolved again before installation.

| Loader | Installation / launch path |
| --- | --- |
| Fabric | Official Fabric metadata; existing 1.8.9 Legacy Fabric routing retained |
| Forge / NeoForge | Official SHA-1-verified installers with isolated processor execution |
| Quilt | Official Quilt metadata |
| Legacy Fabric | Official metadata or a complete local Prism profile |
| Babric | Official metadata or a complete local Prism profile; Beta 1.7.3 |
| Ornithe | Official gen2 Fabric metadata or a complete local Prism profile |
| BTA (Babric) | Official extracted BTA Prism `mmc-pack.json`, preserving custom loader, Java requirements, libraries and modified game JAR |
| LiteLoader | Installed version JSON or complete patched Prism profile; LaunchWrapper/tweaker preserved |
| Rift | Installed version JSON or complete Prism profile; client tweaker preserved |
| Java Agent / NilLoader | Local self-contained JAR with `Premain-Class`; verified per-pack `-javaagent` |
| Risugami's ModLoader | Matching local ZIP/JAR patch merged into a separate game JAR without modifying the original |
| Vanilla | Minecraft without a loader |

Versions come from Mojang's live manifest. Offline choices cover 1.8.9–26.3 plus historical versions needed by old loaders. This does not mean every loader supports every version. Babric/BTA target Beta 1.7.3; Rift targets 1.13/1.13.2; LiteLoader targets 1.12.2 and earlier; Risugami's ModLoader targets 1.5.2 and earlier. Official metadata or the selected installed profile determines an exact combination. Ornithe gen1 profiles must not be treated as gen2.

Historical executable files are not downloaded from arbitrary mirrors. Users select installed profiles/JARs/ZIPs. Background preparation requires all local patches and libraries; an incomplete Prism metadata cache is insufficient. Agent manifests with external `Class-Path` dependencies are rejected.

Local assets are independently copied under `.centuria-loader`. Profiles, agents, patches, custom game JARs and library hash lists are verified with SHA-256. Imported JVM arguments are restricted; agent/classpath overrides are rejected. Account, UUID, token and game-directory arguments are rebuilt from the current Centuria session. Source accounts and launch commands are not imported. Patch archives have path/size bounds; remote official BTA game/patch files require HTTPS and profile SHA-1 verification.

Loader support does not port Centuria's custom in-game Esc/HUD/zoom runtime to every loader; that runtime remains on the Fabric path. Forge/NeoForge/Quilt packs use their own mods.

## Historical validation

37 local loader/launch/hostile-profile checks passed, including actual execution of two synthetic agents before a synthetic game main class; 18 JavaFX checks covered all selections, required local files, theme badges and counts. Eight BTA/Rift import checks covered account/command exclusion and independent custom runtimes.

Official-file preparation was checked for Babric 0.20.1/Beta 1.7.3, Legacy Fabric 0.16.10/1.8.9, Ornithe 0.20.1/1.8.9 and BTA 8.0.1. The BTA profile resolved 17 applicable libraries and Linux GLFW natives. Cached legacy asset trees/path traversal and previous loader/mrpack/import/security regressions were also checked.

These are resolution, preparation, copying, synthetic launch and UI checks, not real-account gameplay certification across all 13 loaders. Historical mod/version combinations remain incompletely tested. Reports under `verification/loader-badges/` and `verification/loaders/` are local and excluded from Git.

References: [Modrinth loaders](https://docs.modrinth.com/api/operations/loaderlist/), [Babric](https://meta.babric.glass-launcher.net/), [Ornithe](https://meta.ornithemc.net/), [Legacy Fabric](https://meta.legacyfabric.net/), [BTA installation](https://www.betterthanadventure.net/installation-guide/), [official BTA Prism packages](https://github.com/Turnip-Labs/bta-fabric-instance-repo/releases).
