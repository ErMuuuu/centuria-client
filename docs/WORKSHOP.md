# Centuria Workshop

Open **Right Shift** in a world, or **Esc → Client Features**. The original Minecraft title menu stays intact. Workshop uses Centuria's charcoal/gold design and Minecraft's native buttons, text entry, keyboard focus and narration; no competing client's code or artwork is included.

## Features and favorites

Search by English/Turkish feature name or internal ID. The toolbar filters All, Favorites, Gameplay, HUD and Visuals; native text entry searches the cards. Each card has an original line icon, a separate **Options** action, an enabled/disabled status strip and a star for favorites. The left profile column stays available while navigating settings. Favorites persist per modpack. **Keys** switches the feature cards to key assignment; Esc cancels capture and Backspace/Delete clears it. Right Shift remains reserved for opening Workshop, and Left Alt cannot become Zoom.

Wide screens use a three-column card grid; narrower screens adapt to two or one columns. The Features/Keys card list scrolls smoothly in pixels with the mouse wheel or fractional touchpad input. Its header/search/profile column stays fixed; partially visible cards are clipped and only their visible part can be clicked. The footer arrows smoothly move through the viewport. Search/category changes reset the list to the top; toggles and favorites retain its current position. Settings and profile forms retain their Previous/Next navigation. Rounded glass panels, native switches, live previews and real Minecraft sliders share one visual language across the studios.

The original seven native feature toggles remain available. HUD cards toggle individual widgets. Their **Options** pages provide size/opacity sliders, background visibility, text colors/shadow and a direct link to edit that widget's position; the **HUD editor** positions them. **Crosshair** and **Profiles** open their dedicated studios. Pages adapt to the current GUI size; Previous/Next controls keep small screens usable.

## Crosshair Studio

- Four shapes: Cross, Dot, Ring and Brackets.
- Eight color presets plus separate red/green/blue adjustment.
- Length, gap, thickness, opacity, outline and center-dot controls.
- Dynamic gap expands while sprinting; the preview demonstrates both states.
- The exact same geometry paints the preview and gameplay; the preview magnifies small designs up to 4×. Geometry is cached until its inputs change.
- Custom rendering replaces the vanilla crosshair only in first person during gameplay. F1, open screens, third person, spectator mode and the default disabled state retain normal behavior.

Changes save per pack in `config/centuria-crosshair.json`. Invalid files are preserved and reported instead of overwritten with defaults.

## Expanded HUD

15 widgets are available: FPS, left/right CPS, ping, keystrokes, coordinates, facing direction, armor durability, held item, potion effects, local clock, session duration, JVM memory, horizontal movement speed, biome and inventory item count.

The original four widgets keep their existing positions, scales, opacity and visibility. Added widgets start disabled. Data comes from the local game: no extra ping requests or fake counters. Item count totals the main 36 inventory slots; speed is horizontal velocity in blocks/metres per second. Session time starts when the player joins the world and includes time spent in menus. JVM memory describes the game process, not system-wide memory. Missing version-specific values are shown as unavailable.

HUD widgets use compact charcoal cards, fine borders and colored semantic line icons. Type accents identify FPS, ping, location, equipment, time, memory and inventory at a glance. Keystrokes use rounded keycaps. Active potion effects are individual compact rows: a type-specific symbol (for example running, sword or heart), a clipped name and a separate right-aligned countdown. Unknown/modded effects retain a potion symbol. Icon/surface opacity follows each widget, background-off leaves glyphs and text, and the existing positions/scales/text colors remain in place.

Armor uses native item icons and remaining/maximum durability; items below 10% durability use a warning color. Item textures remain provided by the user's game/resource packs.

In the HUD editor, Previous/Next selects among all widgets. Drag to position; arrow keys move one GUI pixel. Size ranges from 50–250%; opacity from 0–100%. Grid mode snaps dragging to 8 GUI pixels. **Align** adds magnetic alignment to screen edges/center and enabled widgets within five GUI pixels; mint guide lines show the target during movement. Disable Align to position freely. **Shift-click** adds/removes widgets from the selection; dragging a selected widget moves the group while retaining spacing and clamping the group to the viewport. **Select all / Ctrl+A** selects enabled widgets. Arrow keys move the selection by one GUI pixel, or ten with Shift.

**Undo / Ctrl+Z** and **Redo / Ctrl+Y / Ctrl+Shift+Z** restore the last 50 editor changes, including complete drags and group size/opacity/visibility/reset changes. Selection changes are not edits; a click without movement creates no history. New edits clear redo. History lasts for the current editor session. Hide controls frees the inspector area. Reset changes only the selected widgets. Disabled/transparent elements stay available as editable previews. A failed save is displayed and requires an explicit unsaved exit.

HUD state remains in `config/centuria-hud.json`. Extended metrics are sampled four times per second when needed; disabled extended widgets do not cause inventory/effect sampling unless the editor is open.

## Profiles

**Profiles → Save new** captures the current HUD, crosshair, native feature toggles and their key assignments. Profiles are local to each pack, with a maximum of 24 entries and names of 1–40 characters. Select a profile to update/export/delete it, or press its **Apply** button. Overwrite and Delete require a second confirming click.

The first open creates Centuria PvP, Survival and Minimal examples if no profile store exists. **Presets** adds missing examples without replacing existing profiles. They are editable starting points; automatic server switching is opt-in through the Server profiles page.

Import/Export uses Minecraft's bundled TinyFD native file chooser and a small JSON document. Import adds a new independent profile and does not activate it automatically. Export preserves existing files; choose a new filename. Only allowed settings are imported/exported: accounts, secure sessions, proxy addresses, JVM arguments, installed mod JARs, worlds and external paths are excluded. Switching a Workshop profile does not change the selected modpack or install/remove mods.

Applying a profile validates all three destination files before writing. Replacement uses staged atomic writes and rolls back already-written files if a later write fails. Corrupt files are preserved for repair. Profile storage is `config/centuria-profiles.json`; favorites use `config/centuria-workbench.json`.

## Server profiles

While connected to a multiplayer server, open **Workshop → Server profiles**, select a saved profile in the main list and choose **Link selected here**. The association takes effect on the next connection. **Unlink server** removes the association and keeps the current settings. The page shows the current association; singleplayer worlds cannot be linked.

Matching uses the exact normalized hostname and port, including the default 25565. Hostname case, a trailing dot and IPv6 spelling are normalized locally; there are no wildcard matches, SRV lookups or extra network requests. Different ports and subdomains remain separate. Links are local per pack, limited to 128, stored in `config/centuria-server-profiles.json` and excluded from shared profile exports.

A linked profile applies once per connection, after entering the world. It does not repeatedly override edits or reapply on respawn. An open Workshop/HUD editor defers automatic switching. Disconnecting restores the complete configuration from before joining; unlinked servers and singleplayer retain that configuration. To keep changed settings in the named server profile, explicitly overwrite that profile before leaving.

Before applying, a validated return snapshot is atomically saved to `config/centuria-server-return.json`. If the game closes/crashes while connected, the next startup restores that snapshot before further automatic switching. Successful return or explicit unlink removes the checkpoint. Broken link/return/settings files are preserved and reported rather than silently replaced. Profile deletion removes its server links. No accounts, worlds, installed mods or proxy settings are part of these operations.

## Optional launcher integrations

The launcher Features page now also includes these opt-in cards, resolved from their own Modrinth projects for the selected Minecraft version and loader:

| Card | Project |
| --- | --- |
| Minimap and waypoints | [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) |
| World map | [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map) |
| Proximity voice | [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) |
| Replay recording | [ReplayMod](https://modrinth.com/mod/replaymod) |
| Shulker preview | [Shulker Box Tooltip](https://modrinth.com/mod/shulkerboxtooltip) |
| Chat avatars | [Chat Heads](https://modrinth.com/mod/chat-heads) |
| Food/saturation information | [AppleSkin](https://modrinth.com/mod/appleskin) |
| Dropped item physics | [ItemPhysic Lite](https://modrinth.com/mod/itemphysic-lite) |

These are third-party integrations, not native Centuria implementations. They download only when enabled by the user, retain their own licenses/settings, require a game restart and may be unavailable for a particular version/loader. None of their JARs are bundled in this source change. Voice requires compatible server support and uses UDP separately from Centuria's TCP game proxy. Replay integration does not implement Lunar Rewind or a Centuria recording backend.

## Validation

Portable regression checks cover old HUD migration, all widget drag/scale bounds, geometry caching, profile validation/limits/import/export, preservation of malformed files, forbidden/reserved keys and responsive Workshop geometry. Native test fixtures use synthetic identities and isolated worlds; no real Microsoft sessions, servers or existing personal worlds are used. See the accompanying development verification notes for version-specific results. Native client modules are part of the shared modern Fabric runtime; the 1.8.9 adapter retains its legacy feature screen and does not expose this unsupported editor.


Development validation on 17 December 2026: native Minecraft 1.21.1 tests passed search, favorites, key capture, all HUD samples (including actual equipment/effects), profile save/apply, malformed-destination preservation, drag/editor navigation and all four screens at 320×240. An isolated 26.3 / Fabric 0.20.1 world with the performance pack and e4mc passed Workshop/search, Crosshair Studio, presets, HUD editor and all extended metric adapters. Modrinth returned Fabric-compatible releases for all eight optional projects on both 1.21.1 and 26.3. These API checks establish availability, not a gameplay test of every optional mod together. Native file-picker interaction and voice/replay sessions are not part of the automated game fixture.


## Design reference and development captures

The structure was studied from the user-supplied Lunar mod-grid reference, [Lunar's current mod/HUD navigation](https://www.lunarclient.com/news/getting-started-with-lunar-client), [its per-feature appearance controls](https://www.lunarclient.com/news/how-to-use-the-waila-mod-on-lunar-client) and [Laby's consistent menu/theme system](https://laby.net/client/mods/user-interface). Centuria's code, icon drawings, profile controls, gold/mint palette and runtime adapters are original. The original Minecraft title menu and the crisp pause background remain intact.

These are real 1280×800 development captures from an isolated Minecraft world with a synthetic identity; they are not screenshots of a published release. Small GUI layouts are independently checked at 320×240. The final color control also shows a live swatch.

![Centuria feature cards and profile sidebar](images/workshop-features.png)

![FPS appearance settings with native sliders and live preview](images/workshop-fps-options.png)

![Crosshair Studio in the shared settings design](images/workshop-crosshair.png)

![Local profiles and import/export controls](images/workshop-profiles.png)

## HUD artwork and pause branding captures

The following isolated native-game captures demonstrate real sampled equipment and active effects. The pause logo is an opaque white version of Centuria's own artwork, with a white wordmark. Its rasterizer accepts different source image sizes and keeps a drawn Centuria fallback if the image cannot be loaded.

![Symbolic HUD widgets](images/hud-symbols.png)

![White Centuria pause branding](images/pause-white-logo.png)
