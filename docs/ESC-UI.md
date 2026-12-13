# Esc menu and related screen design

Centuria Features 1.6.0 extends its dark/gold design beyond the pause menu to options, Mod Menu, Centuria features, advancements, statistics, world options and link/friends-list confirmation screens. Native actions, callbacks, game data, disabled states, mouse/keyboard targets and meaningful content artwork remain intact.

The main options screen uses native widgets in a two-column layout. Sound, controls, mouse, keybinds, language, chat, resource packs, accessibility, online options and credits share panel/button/list/search/slider styling. Sodium/Reese controls follow the accent palette. Native slider values, overflow scrolling and tooltips remain native.

The theme draws after each screen's background and before its controls, avoiding the original confirmation texture covering the new panel. Vanilla and Paginated Advancements frames have separate adapters; their trees, tabs and pins retain native behavior. Only the Esc screen family is selected: inventories, chests and the title screen are excluded.

## Historical validation and limits

Options version 1.5.0 passed 47 real-game checks with the full preset/Turkish and 48 with standalone/English, including categories, returns, FOV editing, searching and scrolling. Version 1.6.0 exercised accessible native Esc actions and returned from external-link confirmations without opening a browser. Player reporting stayed disabled in single-player; no real friends-list/report service was used.

Validation used Minecraft 26.3. Older or incompatible render APIs retain native screens; not every game version has been played physically. The harness changed only its own Hyprland test window to floating 1280×800, never global compositor settings. Native two-column screens require at least 320 GUI pixels; reduce GUI scale in very narrow layouts.

Local evidence and previews live under `verification/settings-theme/` and `verification/esc-theme/`, intentionally excluded from the public repository. Input validation is documented in [inventory movement](INVENTORY-INPUT.md) and [zoom](ZOOM.md). Restart the launcher and game to use a new runtime.
