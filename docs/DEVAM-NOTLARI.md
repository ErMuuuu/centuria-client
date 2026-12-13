# Historical development checkpoint notes

This file preserves the meaning of the 12–13 December 2026 handoff notes in English. Earlier incomplete states below are historical. Current behavior is documented in [zoom](ZOOM.md), [the preset](FABULOUSLY-OPTIMIZED.md), [loaders](LOADER-CATALOG.md), [Linux](LINUX.md) and [Windows](WINDOWS.md). Original notes and files remain in ignored local backups; historical checkpoints are not approved release packages.

## Original checkpoint layout

The backup separated current source, the last delivered Windows app/runtime/source copy, handoff notes, and compiled comparison JARs. The then-current runtime was 1.3.0; the last delivered embedded runtime was 1.2.1. Older machine-specific scripts and PIDs were not reusable instructions. Original OneDrive/Desktop projects were preserved; unrelated working copies were not mixed in.

Centuria/freebuff package names came from the same project's history. Shared modules were `core`, `launcher`, `presence`, `features-runtime`, `fabric-1.21.1`, `fabric-1.8.9` and `centuriafeatures`. Builds used JDK 21, JavaFX 21.0.2, Gradle 9.5.1 and pinned/checksummed MinecraftAuth 5.0.2. Runtime bytecode targeted Java 8; the 26.3 gameplay harness required Java 25.

## Keybind/zoom work at the incomplete 1.3.0 checkpoint

`RuntimeBindings` stored symbolic names such as `KEY_G` in each pack's `config/centuriafeatures.json`, not SDL/GLFW/LWJGL numeric codes. Hold actions, movement toggles, optional Fullbright/Night Vision/No Hurt Cam keys, conflict detection, clearing and reset were added. The UI supported choosing a feature/key, Esc cancellation and Backspace/Delete clearing.

The 26.3 camera investigation found that `extractRenderState` writes `calculateFov(float)` directly to the projected `fov` field; the older getter hook did not affect that image. The new hook changed the actual calculation and avoided a second getter multiplier, retaining older getter fallbacks. Launcher lowercase toggle settings and in-game camelCase fields were synchronized.

At that checkpoint, a real `KeyEvent` G-binding assertion still failed even after inherited public screen methods were included in lookup. The recommended investigation covered generated override signatures, waiting/bindings state after rebuild, raw-event/scancode mapping, persistence errors and the subsequent live-camera calculation. Passing 22 binding/projection, 184 input/layout, earlier 19 preset and nine JavaFX preset checks did not establish completion. The final EXE smoke and broad regressions had not yet been repeated.

The machine also showed native `0xC0000005` exits with Sodium 0.9.4/0.9.2 and Lithium+FerriteCore, including an agent-free Sodium comparison. Logs reported Intel UHD/OpenGL 3.3; the driver cause was not proved and did not establish universal mod failure. A Lithium-only fixture reached the G assertion, so the temporary manifest was narrowed for investigation.

## Preset behavior and later replacement

`presetId`, `presetVisited` and `presetReady` separated suggestions from installed/visited packs. Startup added a pinned, unvisited Centuria Performance suggestion without network/mod downloads. A marker prevented a deliberately deleted suggestion from reappearing. Visiting details made it persistently eligible in Play without stealing the preferred pack. Preparation ran in a worker and again before launch when needed, with pinned hashes, staging/rollback and disabled-state preservation.

Only one preset had a defined purpose; two additional proposed presets were never completed and must not be advertised as finished. The original checkpoint contained only Lithium 0.26.6 for 26.3/Fabric 0.20.1, with no measured FPS claim.

That temporary restriction was later replaced by the complete pinned FO 15.0.0-beta.6 archive: 48 mods, two indexed resource packs and 50 overrides. Revision 2 upgrades exact recognized old Lithium to upstream 0.26.4 while preserving disabled state. Worlds/unrelated files remain, conflicts are reported and failed operations roll back. Thirty-eight backend and nine UI checks passed. See the current preset document rather than the obsolete Lithium-only checkpoint.

## Linux port and later zoom correction

The Linux port added platform JavaFX libraries, jlink/jpackage PNG/runtime checks, executable-mode-preserving runtime copies, xdg-open integration and libsecret/Secret Service sessions while retaining Windows DPAPI. Initial port checks used synthetic accounts and isolated files/keyrings, not real accounts/gameplay.

Runtime 1.3.1 subsequently resolved the G test issue: the old numeric values were not SDL scancodes. Real game constants corrected the harness. The runtime also mapped Return/Enter and avoided double zoom while Zoomify was active. In real Linux Minecraft 26.3 with temporary worlds, 19 standalone and 20 full-FO checks passed: C/custom G gave 70 → 24.5 → 70, and FO/Zoomify C gave about 70 → 17.55 → 70 with a single multiplier. Earlier G failures no longer described the current result. Runtime 1.6.1 later removed Left Alt from zoom; see the current zoom document.

## Safety and evidence boundaries

Public documentation and release text now use English. The app's default language is English; optional localization resources remain separate from its public documentation. Preserve original data and compare/hash development transfers. Do not repurpose HOME/USERPROFILE, reuse old process IDs or attach a harness to the user's game.

Authentication must use Centuria's own configured public client ID and the consumers OAuth → Xbox → XSTS → Minecraft entitlement/profile flow. Never request passwords, embed a client secret, borrow another launcher's identity, export keyring contents or send secrets to nonofficial endpoints. Offline accounts must not bypass game ownership checks. Real skin uploads require user-selected content and explicit confirmation.

Historical game harnesses used their own synthetic identity, `accessToken=0`, game directory and process; they were not Microsoft sign-in/ownership tests or a new offline production flow. Agents remain verification-only. Backups excluded real credentials, user worlds/chat, browser/Google profiles and personal launcher data. Re-add Microsoft accounts on a new device.

Local fixtures/results were retained under ignored `verification/keybinds-presets/` and related directories. Missing generated fixtures should be recreated in fresh test roots rather than colliding with old output. Their contents are not shipped in source or application releases.
