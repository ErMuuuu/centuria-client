# HUD editor and Centuria Workshop — runtime 1.12.0

The original FPS/CPS/ping/keystrokes editor now includes 15 widgets, a snap grid and a searchable Workshop with favorites, Crosshair Studio and portable profiles. Existing HUD files migrate without changing the original four elements. New widgets start disabled.

See [Workshop controls, profile format and compatibility](WORKSHOP.md) for the current feature set. The section below records the original editor's behavior and initial verification.


Press **Right Shift** during gameplay, or use **Client Features** at the lower left of the pause menu. The panel contains the existing feature toggles/keybind controls and a **HUD editor** card. Closing a panel opened directly from gameplay returns to the game; opening it from pause preserves the original pause screen.

The live HUD includes FPS, left/right CPS, ping and keystrokes. FPS is sampled from Minecraft's own counter. CPS counts actual left/right mouse press callbacks in the preceding second; holding a button is not an extra click, and menu clicks are excluded. Ping uses the current player's tab-list latency, without making extra network requests. A single-player latency of 0 ms is normal; unavailable latency is shown as `-- ms`. Movement/jump labels follow Minecraft's configured keybindings, and the tiles highlight the current pressed state. HUD drawing respects F1 and is suspended while other screens are open.

In the editor:

- Drag an element directly, or select FPS/CPS/PING/Keystrokes in the inspector.
- Use **Size −/+** to change that element from 50% to 250%, in 10% steps.
- Use **Opacity −/+** to change its background and text from 0% to 100%, in 5% steps.
- **Visible** enables/disables only the selected element. Disabled/fully transparent elements remain visible as editable previews, so they can be recovered.
- Arrow keys move the selection by one GUI pixel. **Hide controls** frees the inspector area for placement; **Show controls** brings it back.
- **Reset** restores only the selected element. **Save and back** or Esc saves and returns to the previous screen. A save failure remains visible and offers an explicit return without saving.

Positions are stored relative to the available screen space and clamped after resizing/scaling. Each pack has its own `config/centuria-hud.json`, separate from launcher accounts and `centuriafeatures.json`. Drag release and setting changes save atomically; startup validates stored dimensions, positions and opacity. A malformed file is not silently overwritten. The shared runtime suppresses matching older core HUD renderers while active, avoiding duplicate FPS/CPS/keystroke displays; standalone legacy adapters retain their original behavior.

The shipped editor uses the modern Fabric rendering path. Minecraft 1.21.1 was tested in an isolated synthetic-profile world. 26.3's HUD/mouse/pose entry-point signatures were checked against the real game classes; a 26.3 gameplay session was not run for this change. The 1.8.9 adapter retains its existing HUD/GUI path, without exposing an unsupported editor.

## Validation

643 layout/persistence checks cover scale bounds, off-screen clamping, resolution changes, JSON round trips and malformed input. Real Minecraft 1.21.1 checks cover native FPS and HUD drawing, 3 left/2 right native mouse callbacks, exclusion of menu clicks, the lower-left pause entry, editor navigation, dragging, native size/opacity controls, disk persistence, inspector collapse/expand, Right Shift routing, and native save/quit. The final pass also enables older core HUD modules to check that the shared HUD remains the sole renderer of those elements. These local checks are not a real-account or remote-server latency test.

![HUD editor](images/hud-editor.png)

![Client Features panel](images/client-features.png)

![Pause-menu Client Features shortcut](images/pause-client-features.png)

## Runtime 1.11.0 — recovery and confirmations

Centuria settings saves now preserve a bounded local history. Saved feature changes, crosshair visibility and applied profiles show brief top-center confirmations while the gameplay HUD is visible. Failed feature saves leave the active toggle unchanged. The launcher exposes history and diagnostic checks in **Help & recovery**; see [recovery details](RECOVERY.md).

## Runtime 1.12.0 — in-game Skin Studio

The pause-menu skin button now opens a native in-game editor. Choose a validated PNG, switch Classic/Slim, rotate its 3D preview and explicitly upload it through the running game session. The launcher can remain closed. See [in-game Skin Studio](IN-GAME-SKIN-STUDIO.md) for session, file and skin-cache limits.
