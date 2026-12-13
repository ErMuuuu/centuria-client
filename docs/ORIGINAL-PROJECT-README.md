# Centuria Client — historical architecture overview

This is an English historical overview, not the current platform/release support matrix. See the root README and platform documents for current downloads and limitations.

A version-agnostic, performance-first Minecraft client built on **Fabric** with a
single shared core and thin per-version adapters — plus **Centuria Launcher**, a
standalone JavaFX desktop launcher (Microsoft sign-in, verified Java Edition access,
modpack engine, Modrinth store, jpackage-packaged .exe).

**Targets:** Minecraft **1.21.1** (Java 21, Fabric) and **1.8.9** (Java 8, Legacy Fabric)
from one codebase. Features are written once, in `core`, and never touch a
Minecraft class.

---

## Architecture

```
freebuff/
├── core/                     ← 100% version-agnostic (Java 8, no MC imports)
│   └── src/main/java/dev/freebuff/core/
│       ├── ClientBootstrap.java        Boot sequence + screen plumbing
│       ├── event/                      EventBus (MethodHandle), @Subscribe, 8 events
│       ├── module/                     Category, Module, ModuleManager, examples
│       ├── setting/                    Setting<T>, Boolean/Number/Mode/Color
│       ├── hud/                        HudModule, HudManager, impl/ elements
│       ├── ui/                         ClickGuiScreen, CategoryPanel, SettingRow
│       ├── render/                     RootCanvas, FontEngine, Theme, Animation
│       │   └── item/ItemOps            Armor/item draw abstraction
│       ├── config/ConfigManager        Gson, atomic save, hot reload
│       ├── version/                    MinecraftAdapter portal + VersionProvider
│       └── util/                       KeyCodes (GLFW), Timer
│
├── fabric-1.21.1/            ← Modern adapter (Java 21, Loom, yarn 1.21.1)
│   └── src/main/java/dev/freebuff/modern/
│       ├── Activator                   ClientModInitializer
│       ├── ModernHooks / ModernState   Mixin → core bridges
│       ├── adapter/                    ModernAdapter, Canvas, FontEngine, Items
│       ├── mixin/                      7 mixins + 1 accessor (see below)
│       ├── input/InputState            CPS ring buffers
│       └── ui/                         FreebuffTitleScreen, ModernGuiWrapper
│
├── fabric-1.8.9/             ← Legacy adapter (Java 8, Legacy Fabric yarn)
│   └── src/main/java/dev/freebuff/legacy/
│       ├── Activator, LegacyHooks, KeyTranslator, LegacyGuiWrapper
│       ├── adapter/                    LegacyAdapter, Canvas (GL11/GlStateManager)
│       ├── mixin/                      7 mixins + 1 accessor
│       ├── input/InputState
│       └── ui/FreebuffGuiMainMenu
│
├── build.gradle / settings.gradle / gradle.properties
└── README.md
```

### The one rule

`core` never imports `net.minecraft.*`. Everything version-specific lives
behind two seams:

1. **`MinecraftAdapter`** — pull-based bridge (fps, gamma, input state, window size, canvas factory, config dir).
2. **Events** — push-based (render2D/3D, tick, motion, keys, packets, world load, shutdown), published by the adapters' mixins.

### Mixin map

| Purpose              | 1.21.1 (modern)                          | 1.8.9 (legacy, yarn names)             |
|----------------------|------------------------------------------|----------------------------------------|
| Tick + shutdown      | `MinecraftClientMixin` (tick, stop)      | `MinecraftMixin` (tick, stop)          |
| HUD overlay          | `InGameHudMixin` (render TAIL)           | `GuiIngameForgelessMixin` (render RETURN) |
| World render         | `WorldRendererMixin` (render RETURN)     | *(EventRender3D via LegacyHooks)*¹     |
| Keys                 | `KeyboardMixin` (onKey)                  | `KeyboardMixin` (handleKeyInput)       |
| CPS clicks           | `MouseMixin` (Mouse.onMouseButton)       | `MouseMixin` (button edge detect in tick) |
| Packets              | `ClientConnectionMixin` (send/handle)    | `NetworkManagerMixin` (send/channelRead0) |
| Motion               | `EntityPlayerSPMixin`-equivalent hook    | `ClientPlayerEntityMixin` (tickMovement) |
| Main menu            | `TitleScreenMixin` → FreebuffTitleScreen | `GuiMainMenuMixin` → FreebuffGuiMainMenu |
| Gamma > 1.0          | `SimpleOptionAccessor` (raw value)       | direct field (`GameOptions.gamma` float) |

¹ Hook `EntityRenderer.render` (or `WorldRenderer.render` RETURN) and call
`LegacyHooks.onRender3D(partialTicks)` if you need 3D overlays on 1.8.9 —
the hook method already exists.

---

## Build

Prerequisites: **JDK 21** (both targets build from it; the legacy adapter
cross-compiles to Java 8 bytecode), Git.

```bash
# Build everything (core + both adapters)
./gradlew build

# Artifacts land here:
#   fabric-1.21.1/build/libs/fabric-1.21.1-1.0.0.jar   (core nested inside)
#   fabric-1.8.9/build/libs/fabric-1.8.9-1.0.0.jar     (core nested inside)

# Skip the legacy target while iterating on modern code
./gradlew :fabric-1.21.1:build

# Regenerate IDE sources after changing mappings/versions
./gradlew genSources
```

`gradle.properties` pins every version (`loomVersion`, `modernYarn`,
`legacyYarn`, ...). Verify current pins against:
- Loom: <https://maven.fabricmc.net/net/fabricmc/fabric-loom/>
- Yarn: <https://maven.fabricmc.net/net/fabricmc/yarn/> (and `maven.legacyfabric.net` for 1.8.9)
- Fabric API: <https://maven.fabricmc.net/net/fabricmc/fabric-api/>

## Run from IntelliJ IDEA

1. `File → Open…` → select the project root → trust + import as Gradle project.
2. Wait for Loom to download/decompile Minecraft (first sync takes a while).
3. Loom generates run configs automatically:
   - **Minecraft Client (fabric-1.21.1)** — modern dev client
   - **Minecraft Client (fabric-1.8.9)** — legacy dev client
4. Pick one in the run configurations dropdown → **Run** (▶). Hotkeys during dev:
   `RSHIFT` opens the ClickGUI; module binds live in the GUI or `config.json`.

### Debugging

- Set breakpoints anywhere in `core` — they work identically on both targets.
- **Mixin debugging:** run with `-Dmixin.debug.export=true` (add to the run
  config's VM options) to dump transformed classes into `.mixin.out/`.
- **Config hot reload:** edit `.minecraft/customclient/freebuff/config.json`
  (1.8.9) or `run/config/freebuff/config.json` (1.21.1 dev) and call
  `ClientBootstrap.get().config().hotReloadIfChanged()` — bind it to a key or
  call it from a slow tick.
- **Event tracing:** `EventManager.bus().dispatchCount` gives you a live
  dispatch counter for the debug HUD.

## Config file

```json
{
  "modules": {
    "Sprint":     { "enabled": true,  "bind": 344, "settings": { "Mode": "Legit" } },
    "Fullbright": { "enabled": false, "bind": -1,  "settings": { "Mode": "Full" } }
  }
}
```

- Saves are atomic (`config.json.tmp` → rename) — a crash mid-write can never corrupt it.
- Unknown modules/settings on load are skipped; missing entries keep defaults.
- Auto-save fires on client shutdown (`EventShutdown`).

## Adding a feature (worked example)

```java
public final class AutoRespawn extends Module {
    private final NumberSetting delay = register(new NumberSetting(
            "Delay", 0, 10, 0.5, 1));                 // slider row in the GUI

    private final ModeSetting mode = register(new ModeSetting(
            "Mode", new String[]{"Fast", "Legit"}, "Fast"));  // dropdown row

    public AutoRespawn() {
        super("AutoRespawn", "Respawns after death", Category.PLAYER);
        setBind(KeyCodes.R);
    }

    @Subscribe
    public void onTick(EventTick event) {
        // core-only code; use VersionProvider.get() for adapter services
    }
}
```

Register it in `ClientBootstrap.start()` with one line:
`modules.register(new AutoRespawn());`

Toggle/bind/settings/GUI/config all come for free. Subscribers register on
enable and unregister on disable — disabled features cost zero dispatch time.

## Adding a HUD element

Extend `HudModule`, implement `draw(EventRender2D, x, y)` (and update
`this.width/height` there), register in the bootstrap. Dragging, anchoring
(quadrant re-anchor), and resolution scaling are handled by the base class +
HudManager.

## Performance notes

- **Event bus:** MethodHandle-bound, pre-sorted snapshot arrays, singleton
  event instances → zero allocation per dispatch, no iterators, no boxing.
- **UI:** every widget draws through one `RootCanvas` batched per call;
  `Animation.approach` is exp-based (frame-rate independent, allocation-free).
- **1.8.9 canvas:** fixed-function GL11 with raw state blocks;
  rounded rects are three quads + four fans per corner batch — no display
  list churn.
- **1.21.1 canvas:** Tessellator + `POSITION_COLOR` quads/fans; switch
  `currentMatrix()` to read the live DrawContext top matrix for pixel-perfect
  output at GUI scale > 1 (documented in the file).

## Mappings reference (verified)

Both adapters are written against **verified** mappings — every class and
method below was confirmed against the remapped jar Loom produced:

- **1.21.1:** yarn `1.21.1+build.3` (modern yarn names, `RenderTickCounter`
  render signatures).
- **1.8.9:** Legacy-Fabric yarn `1.8.9+build.530` — note it **backports
  modern yarn names onto 1.8.9** (`MinecraftClient.getInstance()`,
  `client.player`, `GameOptions.gamma`, `TextRenderer`, `InGameHud.render`,
  `ClientConnection.send/channelRead0`, `ClientPlayerEntity.tickMovement`).
  Method *signatures* stay classic 1.8.9 (`void render(int,int,float)`,
  `keyPressed(char,int)`, `shouldPauseGame()`, `getArmorSlot(3-slot)`).

If you ever switch the legacy target to MCP/Searge names, the equivalents
are: `Minecraft.getMinecraft()` → `MinecraftClient.getInstance()`,
`thePlayer` → `player`, `gameSettings.gammaSetting` → `options.gamma`,
`EntityPlayerSP` → `ClientPlayerEntity`, `onLivingUpdate` → `tickMovement`,
`NetworkManager` → `ClientConnection`, `GuiIngame.renderGameOverlay` →
`InGameHud.render`, `fontRendererObj` → `textRenderer`,
`getCurrentArmor(i)` → `getArmorSlot(3 - i)`, `dispatchKeypresses` →
`handleKeyInput`, `shutdownMinecraftApplet` → `stop`.

The Gradle wrapper (9.5.1) is committed — `./gradlew` works on a clean
checkout with only a JDK 21 installed.

## Centuria Launcher (`launcher/`)

A standalone desktop launcher (JavaFX 21, Java 21). Microsoft device-code sign-in
uses the `consumers` tenant and the developer-provided Client ID from Settings.
MinecraftAuth is pinned to 5.0.2. Java Edition entitlement and profile checks run
before every launch. Missing or revoked sessions, offline identities, and failed
ownership checks cannot launch the game. A modpack is the only launchable unit.

On Windows, sessions are encrypted with current-user DPAPI under
`%LOCALAPPDATA%/Centuria/auth-sessions/`, separately from source and distributable
files. `microsoft-accounts.json` contains public profile metadata only. Original
offline `accounts.json` records are retained read-only. Signing out removes the
encrypted session; pending refreshes cannot restore it.

An HTTP 403 with `Invalid app registration` is reported as a potential pending
Mojang application/API approval. Other 403 responses are reported separately.
No alternate application identity, client secret, or ownership bypass is used.
See `launcher/src/legal/` for MinecraftAuth licensing and source information.

To reproduce the synthetic authentication and UI checks on Windows, set
`JAVA_HOME` to JDK 21 and run `powershell -File verification/Run-MicrosoftAuthChecks.ps1`.
Use `-Offline` after dependencies have been cached. The checks never use a real
Microsoft account or real token. Version argument fixtures are public Mojang
metadata under `verification/auth-fixtures/`.

```
launcher/src/main/java/dev/freebuff/launcher/
├── LauncherApp            JavaFX entrypoint, service wiring, worker pool
├── auth/
│   ├── Account            interface (identity + skin source)
│   ├── MicrosoftAccount   public Minecraft profile metadata (no tokens)
│   ├── MicrosoftAuthService session lifecycle, secure storage, launch gate
│   ├── OfflineAccount     retained legacy data/skin model, never launchable
│   ├── AccountValidator   3–16 chars, [A-Za-z0-9_]
│   └── AccountStore       microsoft-accounts.json metadata + active profile
├── modpack/
│   ├── Modpack            MC/Fabric versions, mods metadata, playtime, banner
│   └── ModpackManager     modpacks.json registry, per-pack dirs, rename/move,
│                          playtime sessions, install dates, banner upload
├── modrinth/
│   ├── ModrinthModels     /v2 search hit / version / file records
│   ├── ModrinthService    search (facets), versions, SHA-1-verified downloads
│   └── ModrinthInstaller  resolve-newest + install/uninstall into pack mods/
├── game/
│   ├── VersionCatalog     dynamic version matrix: full Mojang manifest (1.8.9
│   │                      → latest) + live Fabric loaders, offline fallback
│   ├── VersionManifest    version JSON + client jar (SHA-1)
│   ├── LibraryResolver    rules engine, artifact downloads, natives extraction
│   ├── AssetDownloader    hash-addressed asset store (parallel pool)
│   ├── FabricResolver     meta.fabricmc.net profile merge (Knot main class)
│   └── MinecraftLaunchEngine  arg templating (old+new format), feature-rule
│                          filtering (never --demo), ProcessBuilder, stdout pump
├── config/
│   ├── LauncherPaths      <root>/accounts modpacks versions libraries assets logs
│   └── SettingsStore      RAM (-Xms/-Xmx), language, theme, accent (persisted)
└── ui/                    MainShell (sidebar + top-right account widget),
                           PlayView (launch-target modal), ModsView (card grid),
                           ModpacksView (cards + detail page), AccountView
                           (modal + skin studio + SkinPreview3D), i18n (9 langs)
```

### Run the launcher

```bash
./gradlew :launcher:run      # dev-run from Gradle
```

Everything lives under the launcher root (`%APPDATA%/.centuria` on Windows) —
accounts, modpacks (`modpacks/<name>/` holds each pack's saves/options/logs
and its `mods/`), shared vanilla versions/libraries/assets, and launcher logs.

### Feature highlights

- **Version matrix:** the New Modpack and install dialogs list every Minecraft
  version Mojang publishes (releases from 1.8.9 to the latest, snapshots via a
  filter) plus live Fabric Loader versions — fetched once, cached with a TTL,
  and served from a bundled fallback when offline.
- **Modpack detail page:** custom banner (png/jpg upload, gradient fallback),
  name/MC-version/cumulative-playtime header, and the installed-mods list with
  sorting (name A–Z / Z–A, date added, file size) and per-mod uninstall.
  Playtime accrues per session from launch to process exit.
- **Legacy skin components:** `SkinPreview3D` and existing offline skin data
  remain in the source. Microsoft sessions do not use offline skin editing or
  local identity overrides.
- **Mod thumbnails** route through the launcher's HTTP stack (correct
  User-Agent — JavaFX's own URL loader gets 403'd by CDNs) and decode locally.
- **Launch pipeline:** version JSON + client jar (SHA-1) → libraries (rules
  engine; feature rules are opt-in, so `--demo` can never appear) → Fabric
  merge → assets → ProcessBuilder in the pack's game dir with a verified
  Microsoft profile UUID, Minecraft session token, and `--userType msa`.
  Authentication and ownership checks run before any game preparation.
  Launch diagnostics redact credentials; game Log4j layouts also mask the
  Minecraft token through a process environment lookup, never a plaintext config.

### Package a distributable

```bash
./gradlew :launcher:jpackage            # standalone app image:
                                        # build/jpackage/Centuria Launcher/Centuria Launcher.exe
./gradlew :launcher:jpackageInstaller   # .exe installer (needs WiX 3 on PATH)
```

Both tasks bundle a trimmed Java runtime, carry the launcher icon
(`launcher/centuria.ico`, generated from the Centuria logo art), and work
from a clean checkout with only a JDK 21 installed. Pass `-PappVersion=x.y.z`
to stamp the version. Build outputs live in the system temp dir
(`centuria-build/`) because OneDrive placeholders corrupt Gradle's file snapshots.

---

## License

MIT — do whatever, just don't blame us for anticheat bans.
