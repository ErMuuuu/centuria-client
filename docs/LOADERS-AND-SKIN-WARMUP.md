# Mod loaders and background skin preparation

See the current [loader catalogue](LOADER-CATALOG.md) for additional historical paths. Development `installDist` updates are separate from distributable packages; `start-linux.sh` selects a newer development JAR when it is newer than the packaged application, preserving older outputs.

## Forge, NeoForge and Quilt

Imports, mrpack files and new-pack creation preserve Fabric/Forge/NeoForge/Quilt/Vanilla identities. Non-Fabric loader versions are entered explicitly rather than guessed or silently converted. Quilt uses its official v3 profile API. Forge/NeoForge use the exact official Maven installer and its published SHA-1.

Official installers execute headlessly only in Centuria's isolated `loader-installs/<loader-mc-version>` directory, with an empty dummy launcher profile and separate `user.home`. They do not install into a user's `.minecraft`, Modrinth data or account. No token, account, private JVM setting or user launch command is passed to the installer.

Client processors/patches finish before generated libraries enter Centuria's library directory. Per-version file locking prevents competing installs. Incomplete profiles/libraries never count as a completed install. Installers have a 768 MiB heap limit and 12-minute timeout; cancellation terminates only the owned installer tree.

Loader game/JVM arguments merge with vanilla arguments while retaining FML, `--launchTarget`, module paths and module permissions. Library paths stay inside their root, supplied hashes remain enforced and historical HTTP repository addresses are upgraded to HTTPS. Existing Fabric/Legacy Fabric/Vanilla paths remain intact; unknown loaders and invalid version paths are rejected.

The custom Centuria in-game runtime remains Fabric-specific. Loader launch support does not establish that Esc/HUD/zoom has been ported to Forge, NeoForge or Quilt, or that all mod/version combinations work.

## Background skin preparation

With a saved active account, one minimum-priority daemon begins after a 750 ms delay. Its queue keeps only the newest account job. Without an account there is no network job. No polling or background animation is added.

Anonymous HTTPS GET requests go only to official Mojang profile/texture endpoints, with redirects disabled, bounded responses and validated UUID/texture identities. The job never refreshes tokens, reads the keyring or opens an unlock/sign-in prompt. Generation checks prevent a late response from restoring cache/UI state after sign-out. Upload/change/reset actions retain their ordinary ownership and session checks.

The 64×64 skin, 24/48-pixel heads and first 320×380 3D frame are prepared off the UI thread. The software rasterizer uses the interactive model/UV calculations and yields briefly every eight face groups; it never creates a scene-attached background Canvas. Up to four prepared skins are cached in memory; tokens and warmup results are not written to disk. Header heads and the studio share prepared assets. Hidden/minimized windows stop animation, and late warmup never replaces a local draft.

[Skin history](SKIN-HISTORY.md) is a separate disk-backed library. Its images are not added to this warmup cache. Network failures fall back quietly while normal account/studio retry remains available. Zero latency on every device is not guaranteed.

## Historical validation

Official files, isolated directories and no account/game session were used to prepare Forge 1.20.1/47.4.0 (29 libraries), Forge 1.12.2/14.23.5.2860 (22; LaunchWrapper), NeoForge 1.21.1/21.1.219 (47), and Quilt 1.21.1/0.30.2 (11; Knot). An initial nonexistent Quilt example version was replaced with a version from the official list. All four cached installs were reused offline; cancellation stopped only owned processes.

Synthetic results: 16 loader-command, 71 mrpack, 38 launcher-import, four Vanilla-selection, 34 Modrinth-regression and nine new-pack UI checks passed. Sixteen skin-warmup checks covered anonymous access with an empty token store, delay/priority, shared head/3D cache, UI responsiveness, draft preservation, sign-out and failure. The initial frame matched the interactive renderer pixel-for-pixel. One idle-worker test consumed under 2 ms CPU in 450 ms; this is not a hardware-wide performance promise.

The review also passed 52 studio, 35 skin-service, 23 HTTP-wire, 49 log-redaction, 39 authentication and 131 extended Microsoft regression checks. A clean Linux development startup verified title/WM_CLASS without using the user's account or open client. Local reports live under ignored `verification/loaders/`. That review did not execute native installers or the UI on Windows/macOS, or real-account gameplay.

References: [Quilt Meta](https://meta.quiltmc.org/), [NeoForge client installation](https://docs.neoforged.net/user/docs/client/). Forge/NeoForge installers came from official Maven repositories.
