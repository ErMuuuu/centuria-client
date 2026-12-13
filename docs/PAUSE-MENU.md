# Centuria in-game pause menu

Version 1.6.0 extends the design to the Esc screen family; see [screen styling](ESC-UI.md) and [inventory input](INVENTORY-INPUT.md). The measurements below record the initial runtime 1.4.0 menu implementation.

Modern Minecraft's native pause screen is drawn with Centuria's dark/gold panels: Resume, Options, Mods, Centuria Features and Save/Quit. Other native actions, including advancements, statistics and world options, remain available. Returning from a child screen returns to the same pause screen.

Buttons remain Minecraft widgets with their original save/disconnect callbacks. Drawing and hit targets share `PauseMenuLayout` geometry; keyboard focus, disabled state and narration remain native. Added actions are also native widgets. The menu renders in the game window rather than opening a separate Linux window.

When Mod Menu is installed, its existing action/screen is used. Otherwise Centuria shows a paginated name/version list from Fabric Loader, without installing/removing/deleting mods while the game runs. Features opens the existing feature/keybind screen. Optional localized labels follow game language; vanilla actions keep their own translations.

Incompatible modern render APIs fall back to the standard menu with the Centuria Features button. The 1.8.9 path retains its existing menu action. Real-game design validation covered 26.3, not every Minecraft version.

## Installation

Rebuild the launcher/package, close the old launcher and game, and start Minecraft through the updated launcher. Centuria stages its current embedded `centuria-features.jar` when launching. Press Esc in-game to open the menu.

## Historical validation

3,303 layout/hook checks passed for 5–14 buttons at 320×240–1920×1080 GUI sizes, including panel fit, non-overlapping native hit targets, extraction-hook bytecode and inherited interface text methods. Zoom/input regressions also passed: 23 binding/projection, nine Zoomify/SDL, 184 runtime-menu, eight GLFW and eight legacy checks.

Standalone Minecraft 26.3 passed 28 synthetic-world game checks for drawing/layout, options, mods, features, returns, Esc, Resume and native save/quit. The full FO preset passed 32 checks with native mouse/Enter events, Mod Menu and the same exit flow; FastQuit's server thread completed and `level.dat` existed after saving.

These tests used their own synthetic identity/directories/new worlds, never an existing account, user world or external server. External multiplayer disconnect was not separately exercised; its native callback remains unchanged. Local evidence is under `verification/pause-menu/` and is excluded from the public repository.

Because modern `Component.getString()` is an interface default method, runtime lookup includes inherited public interface methods. Layout is prepared after initialization and finalized on first render after other mods add buttons. Screen/button registries use weak references rather than retaining old screens on every Esc press.
