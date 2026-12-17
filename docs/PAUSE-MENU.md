# Centuria in-game pause menu

## Current design — runtime 1.8.0

The modern Fabric pause screen uses an unblurred world with a neutral translucent black shade. A white silhouette of the bundled Centuria logo sits above exactly three centered native actions: Resume, Settings and Save/Quit (Disconnect in multiplayer). Native callbacks, keyboard focus, disabled state and narration are retained. Unsupported rendering paths restore the original widgets and geometry; the legacy 1.8.9 path retains the existing native menu.

Enabled Centuria features and their current bindings appear at the upper left; selecting the area opens the existing feature/keybind screen. The upper right renders the current player using Minecraft's inventory character renderer, following the mouse. Selecting the character opens the matching Microsoft account's existing Skin Studio in the launcher, restores the launcher even when automatic restore-on-exit is disabled, and leaves the game paused. PNG selection, preview and explicit upload confirmation remain in Skin Studio. Minecraft/server skin caches can require a reconnect before a newly uploaded skin becomes visible in-game. Keep the launcher open to use this shortcut. No automatic upload occurs on clicking the preview.

Small square GitHub and offline update-history controls sit at the lower left, followed by a **Client Features** button. That button opens the same quick panel as Right Shift, including the new [HUD editor](HUD.md). GitHub opens only the publisher profile, `https://github.com/ErMuuuu`, after a click; opening the update log makes no network request. The lower right displays the application version generated from root `gradle.properties`, independent of the in-game runtime version. English/Turkish labels follow the game language.

The launcher creates a loopback-only, random-capability command channel for each launched game. Its only accepted command opens Skin Studio for the account used to launch that game. It transfers no Microsoft credentials, PNG data, file paths or arbitrary URLs, limits request size/time, debounces repeated requests, and closes when the game exits.

Rebuild and restart both the launcher and Minecraft to install the new runtime. Do not reuse an older packaged executable after rebuilding only `installDist`; rebuild `jpackage` as well.

## Validation of runtime 1.7.0

Local checks on 17 December 2026: all-module Gradle build; 528 geometry assertions across 48 GUI sizes; loopback capability/command/debounce/shutdown checks; real Minecraft 1.21.1 in a fresh isolated world with a synthetic identity. The game check verified seven native controls (three primary actions plus four corner targets), blur suppression, a live 3D player, native Settings/Resume/Save and Quit, opening the in-game update log and returning to the same pause screen. The test world completed saving after the native quit callback. The screenshot below is from that isolated session. The existing Fullbright gamma override emitted a brightness option-serialization warning when the settings screen saved options; this is separate from the menu geometry and callback checks.

Minecraft 26.3 inventory-preview and blur entry points were checked against the actual game class signatures, without running a 26.3 gameplay session. Real Microsoft sign-in/skin uploads, remote-server disconnect and the full third-party preset were not tested in this change. Older native preview APIs use shape-based adapters and retain a Skin Studio text shortcut if a renderer is unavailable.

![Runtime 1.7.0 pause menu from the isolated Minecraft 1.21.1 session](images/pause-menu.png)

## Earlier design and historical validation

Version 1.6.0 extends the design to the Esc screen family; see [screen styling](ESC-UI.md) and [inventory input](INVENTORY-INPUT.md). The measurements below record the initial runtime 1.4.0 menu implementation.

Modern Minecraft's native pause screen is drawn with Centuria's translucent dark/gold panels: Resume, Options, Mods, Centuria Features and Save/Quit. Other native actions, including advancements, statistics and world options, remain available. Returning from a child screen returns to the same pause screen.

Buttons remain Minecraft widgets with their original save/disconnect callbacks. Drawing and hit targets share `PauseMenuLayout` geometry; keyboard focus, disabled state and narration remain native. Added actions are also native widgets. The menu renders in the game window rather than opening a separate Linux window.

When Mod Menu is installed, its existing action/screen is used. Otherwise Centuria shows a paginated name/version list from Fabric Loader, without installing/removing/deleting mods while the game runs. Features opens the existing feature/keybind screen. Optional localized labels follow game language; vanilla actions keep their own translations.

Incompatible modern render APIs fall back to the standard menu with the Centuria Features button. The 1.8.9 path retains its existing menu action. Real-game design validation covered 26.3, not every Minecraft version.

## Translucent menu — runtime 1.6.2

The pause screen uses a light full-screen shade, a translucent central panel and translucent buttons. The world remains visible behind every surface. Hover and keyboard focus use brighter borders; the Resume label stays light gold for contrast. Native action callbacks, shared hit-target geometry and fallback behavior are preserved. The design takes visual inspiration from the [Lunar Client Escape menu example](https://www.lunarclient.com/news/introducing-hosted-worlds), retaining Centuria artwork and colors.

The launcher also includes an offline update log and a user-initiated link to the publisher's GitHub profile. Switching light/dark themes dissolves a bounded screenshot into small drifting grains over the live new theme. The effect lasts about 0.72 seconds, allows clicks through, and releases its snapshot on completion, resizing, hiding/minimizing, root replacement or cancellation. A single asynchronous snapshot is capped near 600,000 pixels; its static texture fades with at most 64 small particles. Frames update only opacity and transforms, without pixel-buffer rewrites or texture reuploads. Slow frames disable the particle layer, and rapid toggles cancel pending captures instead of taking another screenshot. Reduced motion disables it. Color-picker adjustments remain immediate.

## Installation

Rebuild the launcher/package, close the old launcher and game, and start Minecraft through the updated launcher. Centuria stages its current embedded `centuria-features.jar` when launching. Press Esc in-game to open the menu.

## Historical validation

3,303 layout/hook checks passed for 5–14 buttons at 320×240–1920×1080 GUI sizes, including panel fit, non-overlapping native hit targets, extraction-hook bytecode and inherited interface text methods. Zoom/input regressions also passed: 23 binding/projection, nine Zoomify/SDL, 184 runtime-menu, eight GLFW and eight legacy checks.

Standalone Minecraft 26.3 passed 28 synthetic-world game checks for drawing/layout, options, mods, features, returns, Esc, Resume and native save/quit. The full FO preset passed 32 checks with native mouse/Enter events, Mod Menu and the same exit flow; FastQuit's server thread completed and `level.dat` existed after saving.

These tests used their own synthetic identity/directories/new worlds, never an existing account, user world or external server. External multiplayer disconnect was not separately exercised; its native callback remains unchanged. Local evidence is under `verification/pause-menu/` and is excluded from the public repository.

Because modern `Component.getString()` is an interface default method, runtime lookup includes inherited public interface methods. Layout is prepared after initialization and finalized on first render after other mods add buttons. Screen/button registries use weak references rather than retaining old screens on every Esc press.
