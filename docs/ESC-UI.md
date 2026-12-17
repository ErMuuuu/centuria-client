# Esc menu and related screen design

## Current behavior in 1.1.0

Minecraft owns the settings layout and native title. Centuria changes the background and control surfaces only: translucent black buttons/sliders with readable labels and focus states. No custom Game settings heading/panel is drawn, and no settings widget positions or dimensions are cached or rewritten. This avoids native relayout fighting a stale custom grid when the window, fullscreen mode or GUI scale changes. Difficulty and its compact lock keep Minecraft's own grouping and callbacks.

The pause menu retains its dedicated design and Client Features shortcut; see [pause menu](PAUSE-MENU.md) and [HUD editor](HUD.md). The earlier layout implementations and screenshots described below are historical.

150 headless regression assertions verify that repeated theme drawing follows the current viewport, does not change native geometry and does not draw duplicate headings. Native Minecraft 1.21.1 resize/fullscreen checks complement those assertions. The same headless checks run on the Windows release runner before publication.


The pause screen itself now uses the minimal white/translucent runtime 1.7.0 design; see [current pause menu](PAUSE-MENU.md). The descriptions below concern the existing related settings screens and historical validation.

Centuria Features 1.6.0 extends its dark/gold design beyond the pause menu to options, Mod Menu, Centuria features, advancements, statistics, world options and link/friends-list confirmation screens. Native actions, callbacks, game data, disabled states, mouse/keyboard targets and meaningful content artwork remain intact.

The main options screen uses native widgets in a two-column layout. Sound, controls, mouse, keybinds, language, chat, resource packs, accessibility, online options and credits share panel/button/list/search/slider styling. Sodium/Reese controls follow the accent palette. Native slider values, overflow scrolling and tooltips remain native.

The theme draws after each screen's background and before its controls, avoiding the original confirmation texture covering the new panel. Vanilla and Paginated Advancements frames have separate adapters; their trees, tabs and pins retain native behavior. Only the Esc screen family is selected: inventories, chests and the title screen are excluded.

## Historical validation and limits

Options version 1.5.0 passed 47 real-game checks with the full preset/Turkish and 48 with standalone/English, including categories, returns, FOV editing, searching and scrolling. Version 1.6.0 exercised accessible native Esc actions and returned from external-link confirmations without opening a browser. Player reporting stayed disabled in single-player; no real friends-list/report service was used.

Validation used Minecraft 26.3. Older or incompatible render APIs retain native screens; not every game version has been played physically. The harness changed only its own Hyprland test window to floating 1280×800, never global compositor settings. Native two-column screens require at least 320 GUI pixels; reduce GUI scale in very narrow layouts.

Local evidence and previews live under `verification/settings-theme/` and `verification/esc-theme/`, intentionally excluded from the public repository. Input validation is documented in [inventory movement](INVENTORY-INPUT.md) and [zoom](ZOOM.md). Restart the launcher and game to use a new runtime.

## Difficulty control layout correction

The main options grid treats the difficulty selector and its lock as one cell. The cycling selector keeps its native callback and readable label; the lock remains a compact square (at most 20 GUI pixels), centered beside it with a separate hit target. The fix recognizes named `PressableWidget` cycling controls rather than stretching the lock into a full-width button. Locked/hardcore disabled states and native confirmation remain unchanged.

Validation on 17 December 2026: 540 layout checks across GUI sizes/control counts, plus an isolated Minecraft 1.21.1 world verifying the visible difficulty label, compact non-overlapping lock, native difficulty cycling and the lock confirmation/cancellation. [Actual test screenshot](images/settings-difficulty-fixed.png).

## Translucent settings buttons and native title screen

Settings buttons now use translucent black surfaces with light labels and subtle white hover/focus edges, matching the minimal pause-menu direction. This includes normal buttons, cycling controls, the compact difficulty lock and slider surfaces. The older `renderWidget` path paints the surface and delegates label drawing to Minecraft; the newer extraction path replaces the shared sprite while preserving the native label, cursor and input pipeline. The lock has a small monochrome glyph, with native state, confirmation and disabled behavior unchanged. Styling is enabled only for the settings/Esc screen family, so the title screen and its native buttons keep Minecraft's own rendering.

Both the 1.21.1 and 1.8.9 adapters no longer register title-screen replacement mixins. Their historical marker classes contain no injection, and the former custom-screen source remains unused. Minecraft owns its panorama, menus and first-run onboarding.

The full project build and isolated Minecraft 1.21.1 checks passed: native title class and unthemed title controls, translucent settings appearance, readable difficulty, compact lock, cycling/lock confirmation and pause-menu return/resume/save-quit. The missing optional system narrator library is unrelated to these UI checks. The 1.8.9 adapter was compiled; a legacy game session was not run.

[Actual settings screenshot](images/settings-translucent.png).

## 1.1.0 resize evidence

![Native options layout after fullscreen and GUI-scale changes](images/settings-110-fullscreen.png)

Minecraft 1.21.1 isolated-world checks passed at GUI viewports 467×492, 960×540 and 640×360, including fullscreen transitions, difficulty cycling, lock confirmation/cancel and native save-and-quit.
