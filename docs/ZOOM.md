# Zoom — Minecraft 26.3 / Linux validation

Runtime **1.6.1** removes Left Alt from zoom. The default key is **C**, so Alt+Tab does not zoom. Legacy `KEY_LALT` zoom bindings migrate to C, and Left Alt cannot be reassigned to zoom in-game. Other feature bindings remain unchanged; the older `CenturiaInput` default is also C.

The latest local regression run passed 29 binding/projection, nine Zoomify/SDL, 184 menu/input, ten GLFW and ten legacy checks, covering default Alt/Alt+Tab, legacy Alt records, C and custom bindings. Restart both launcher and Minecraft to load the new runtime.

## Use and implementation

In the Fabulously Optimized preset, hold and release Zoomify's default **C** key. For Centuria's own zoom, enable **Features → Zoom** and use C or a custom binding saved through **Features → Keybinds**. Menus, chat and missing-player screens block Centuria zoom.

While Zoomify is actively zooming, Centuria does not multiply FOV again. When Zoomify is inactive or absent, Centuria's own key behavior works independently. SDL `KEY_RETURN` maps to portable `KEY_ENTER`.

Physical codes on 26.3 are resolved from game classes. Earlier test constants G=103, Esc=27 and Backspace=8 were not SDL scancodes; corrected fixtures use G=10, C=6, Esc=41 and Backspace=42. Stored bindings remain symbolic `KEY_G`/`KEY_C`.

Minecraft 26.3 writes `Camera.calculateFov(float)` into the `fov` field used by projection. The runtime hooks that actual path and avoids applying a second multiplier in the getter. See the [26.3 input migration reference](https://docs.neoforged.net/primer/docs/26.3/).

## Historical gameplay validation

The initial 1.3.1 unit run passed 23 binding/projection, nine Zoomify/SDL, 184 menu/input, eight GLFW and eight legacy checks. The real-game harness used Minecraft 26.3, Fabric 0.20.1, Linux Java 25, a synthetic account and a temporary flat world. It launched its own game process directly, without using real Microsoft sign-in, tokens, user worlds or servers. Its agent is not distributed.

- Standalone runtime: 19 checks passed, including native key assignment/cancel/clear/reset and real camera calculations. C and a reassigned G changed FOV **70 → 24.5 → 70**.
- Full Fabulously Optimized (48 mods plus Centuria runtime): 20 checks passed. C changed FOV **70 → about 17.55 → 70**, matching Zoomify's single multiplier. Reassigned G produced **70 → 24.5 → 70**.

Local evidence remains in `verification/zoom/`, excluded from public source. Re-running the historical harness requires a graphical Linux session, Java 25, the public game fixture cache and, for the full test, the pinned FO files. It sends real press/release events only to its temporary game window. No FPS improvement or universal hardware compatibility is claimed.
