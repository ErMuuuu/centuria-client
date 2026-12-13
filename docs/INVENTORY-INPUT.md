# Shift behavior in inventories and chests

Centuria Features 1.6.0 fixes movement input leaking through open screens. The shared runtime previously wrote physical Shift/Ctrl state back to the player's sneak/sprint bindings even with Toggle Sneak disabled. Those movement bindings are now released whenever a menu is open or the player/game screen is unavailable. Physical modifiers and inventory mouse events remain native, so Shift-click still transfers items quickly.

Opening a screen clears Centuria's toggle latches. Physical press edges remain tracked while the screen is open, so closing it with a held key does not create a fresh toggle press. With the feature disabled, world bindings stay under vanilla control; disabling a previously latched feature releases its state once. Minecraft's `ToggleKeyMapping.setDown(true)` toggles instead of assigning, so computed client state is written to its native boolean field rather than toggled each tick.

## Historical validation

- The regression reproduced against runtime 1.5.0: `inventory never injects sneak or sprint` failed.
- 132 unit checks passed: 44 each for SDL, GLFW and LWJGL. Coverage includes inventory/chest/chat/Esc, Shift/Ctrl, custom bindings, held keys while closing, vanilla/client toggles and disabling a feature.
- 31 real-game checks passed in Minecraft 26.3 / Fabric 0.20.1 with Fabulously Optimized and a new synthetic survival world. Sneak remained false in both client and integrated-server state. Shift-click moved six inventory items to the hotbar and eight server-chest items to the player. The cursor was empty and the world saved successfully.
- The game harness injects controlled SDL Shift state into its own JVM and uses real Minecraft mouse/container events. It does not send desktop keyboard input or ship an agent/property in production. This is not a physical-keyboard or external-server anti-cheat certification.
- Zoom/binding, GLFW and legacy input regressions also passed.

Local reports are under `verification/menu-movement/`, excluded from the public repository. No real account, existing world or external server was used. Crash Assistant was disabled only in the verification launcher so failed tests did not open desktop dialogs; the real package retains normal crash reporting.

Restart the launcher and Minecraft to load the updated runtime. The Linux shortcut chooses the newest development/package output; the launcher stages its runtime when starting the game.
