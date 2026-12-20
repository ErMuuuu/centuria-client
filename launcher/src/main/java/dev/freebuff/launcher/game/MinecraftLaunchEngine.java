package dev.freebuff.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.auth.Account;
import dev.freebuff.launcher.auth.MicrosoftAuthService;
import dev.freebuff.launcher.auth.SecretRedactor;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.config.SettingsStore;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import dev.freebuff.launcher.modrinth.ModCompatGuard;
import dev.freebuff.launcher.modrinth.ModrinthService;
import dev.freebuff.launcher.util.Os;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Spawns a fully-resolved Minecraft process for an offline {@link Account}:
 *
 * <ol>
 *   <li>vanilla version JSON + client jar (SHA-1 verified)</li>
 *   <li>Mojang libraries (rules-filtered) + natives extraction</li>
 *   <li>Fabric loader profile merge (Knot main class + loader libraries)</li>
 *   <li>asset index + objects (parallel, hash-addressed)</li>
 *   <li>JVM + game argument construction (modern and legacy formats) with
 *       {@code -Xms/-Xmx} from {@link SettingsStore} and identity args from
 *       the offline account (username, deterministic UUID, dummy token)</li>
 *   <li>{@link ProcessBuilder} launch with stdout pumping</li>
 * </ol>
 *
 * <p>All resolve/launch methods block; call from a worker thread. Progress
 * is reported through the {@code progress} consumer as human-readable lines.</p>
 */
public final class MinecraftLaunchEngine {
    private volatile Consumer<String> skinStudio = uuid -> {};
    public void skinStudio(Consumer<String> action) { this.skinStudio = java.util.Objects.requireNonNull(action); }

    private final LauncherPaths paths;
    private final SettingsStore settings;
    private final VersionManifest manifest;
    private final LibraryResolver libraries;
    private final AssetDownloader assets;
    private final FabricResolver fabric;
    /** Builds/refreshes the per-account skin resource pack (offline skins). */
    private final SkinPatcher skinPatcher;
    /** Installs CustomSkinLoader so skins are visible to other players. */
    private final CustomSkinLoaderInstaller cslInstaller;
    /** Picks (and, when needed, downloads) the Java runtime a pack requires. */
    private final JavaRuntimes javaRuntimes;
    /** Pre-launch mod compatibility pass (dependencies, stale builds). */
    private final ModCompatGuard compatGuard;

    /**
     * Mojang version-JSON "features" the launcher opts into. Feature-gated
     * rules (is_demo_user → {@code --demo}, has_custom_resolution →
     * {@code --width/--height}, quick-play flags) only apply when a launcher
     * explicitly enables them, so this set stays empty: those templates must
     * never expand into our command line.
     */
    private static final Set<String> SUPPORTED_FEATURES = Set.of();

    public MinecraftLaunchEngine(LauncherPaths paths, SettingsStore settings,
                                 ModpackManager modpacks) {
        this.paths = paths;
        this.settings = settings;
        this.manifest = new VersionManifest(paths);
        this.libraries = new LibraryResolver(paths);
        this.assets = new AssetDownloader(paths);
        this.fabric = new FabricResolver(paths);
        this.skinPatcher = new SkinPatcher();
        this.cslInstaller = new CustomSkinLoaderInstaller(paths);
        this.javaRuntimes = new JavaRuntimes(paths);
        this.compatGuard = new ModCompatGuard(new ModrinthService(), paths, modpacks);
    }

    private static final java.util.Set<Process> LIVE_GAMES=java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static boolean hasRunningGames(){return LIVE_GAMES.stream().anyMatch(Process::isAlive);}

    /** A running game plus its process handle. */
    public record LaunchHandle(Process process, String commandLine) {

        /** @return true while the game is running. */
        public boolean isAlive() {
            return this.process.isAlive();
        }

        /** @return exit code (blocks until the game exits). */
        public int waitFor() throws InterruptedException {
            return this.process.waitFor();
        }
    }

    /**
     * Resolves every required file, then starts the game for {@code modpack}.
     *
     * @param progress receives status lines ("Downloading assets 12/400")
     * @param logLines receives each stdout/stderr line from the game
     */
    public LaunchHandle launch(Modpack modpack, Account account,
                               Consumer<String> progress, Consumer<String> logLines)
            throws IOException, InterruptedException {
        return launch(modpack,account,progress,logLines,p -> {});
    }
    public LaunchHandle launch(Modpack modpack, Account account,
                               Consumer<String> progress, Consumer<String> logLines,Consumer<LaunchProgress> stages)
            throws IOException, InterruptedException {
        dev.freebuff.launcher.update.UpdateGate.beginLaunch();
        try {
            stages.accept(LaunchProgress.stage(LaunchProgress.Stage.AUTHENTICATION));
            MicrosoftAuthService auth=MicrosoftAuthService.forPaths(this.paths);
            try(var session=auth.requireSession(account)){
                return launchAuthenticated(modpack,session,auth,progress,logLines,stages);
            }
        } finally { dev.freebuff.launcher.update.UpdateGate.endLaunch(); }
    }
    private LaunchHandle launchAuthenticated(Modpack modpack,Account account,MicrosoftAuthService auth,
                               Consumer<String> progress,Consumer<String> logLines,Consumer<LaunchProgress> stages)
            throws IOException,InterruptedException {
        ModLoaderResolver.validatePack(modpack);
        boolean fabricPack=usesFabric(modpack);
        dev.freebuff.launcher.config.GameProxy proxy=dev.freebuff.launcher.config.GameProxy.load(paths);
        if(proxy.type()!=dev.freebuff.launcher.config.GameProxy.Type.OFF&&!fabricPack)
            throw new IOException("proxy.fabricRequired");
        stages.accept(LaunchProgress.stage(LaunchProgress.Stage.MINECRAFT));
        progress.accept("Resolving Minecraft " + modpack.mcVersion);
        JsonObject versionJson = this.manifest.versionJson(modpack.mcVersion);
        long clientSize=versionJson.getAsJsonObject("downloads").getAsJsonObject("client").get("size").getAsLong();
        Path clientJar = this.manifest.ensureClientJar(modpack.mcVersion,
                done -> stages.accept(new LaunchProgress(LaunchProgress.Stage.MINECRAFT,done,clientSize,true)));

        stages.accept(LaunchProgress.stage(LaunchProgress.Stage.MODS));

        if (fabricPack && CenturiaFeaturesInstaller.supportsInGameFeatures(modpack.mcVersion)
                && !CenturiaFeaturesInstaller.ensureInstalled(this.paths, modpack)) {
            throw new IOException("Could not install the bundled Centuria features runtime");
        }

        // Make the mods directory coherent BEFORE anything is spawned: stale
        // builds get replaced, missing required dependencies (Fabric API &c)
        // are installed, and jars that cannot work with this pack are moved
        // to disabled_mods/. Non-fatal — an offline check never blocks play.
        try {
            if(fabricPack)this.compatGuard.ensureCompatible(modpack, progress);
        } catch (InterruptedException e) {
            throw e;
        } catch (Exception e) {
            progress.accept("Mod compatibility check skipped (" + e.getMessage() + ")");
        }

        // The pack's version metadata names the Java it was built for (21 for
        // 1.20.5+, 17 for 1.18–1.20.4, 8 for 1.16.5 and older). Using the
        // launcher's own bundled 21 for everything is what made Fabric fail
        // on legacy packs, so resolve/download the right runtime here.
        progress.accept("Resolving libraries");
        stages.accept(LaunchProgress.stage(LaunchProgress.Stage.LIBRARIES));
        List<Path> classpath;
        FabricResolver.FabricProfile fabricProfile;
        try (var nativeBatch = NativeLibraryCache.begin(this.paths.nativesDir(modpack.mcVersion))) {
        boolean replace=LocalLoaderSupport.replacesLibraries(paths,modpack);
        classpath = replace?new ArrayList<>():new ArrayList<>(this.libraries.resolve(versionJson, modpack.mcVersion));
        fabricProfile = loaderProfile(modpack,versionJson,progress,stages);
        classpath = FabricResolver.mergeLibraries(this.paths.librariesDir(), classpath, fabricProfile.libraries());
        nativeBatch.commit();
        }
        int javaMajor = this.javaRuntimes.requiredMajor(fabricProfile.mergedJson(), modpack.mcVersion);
        stages.accept(LaunchProgress.stage(LaunchProgress.Stage.JAVA));
        String javaBinary = this.javaRuntimes.ensure(javaMajor, progress,
                (done,total)->stages.accept(new LaunchProgress(LaunchProgress.Stage.JAVA,done,total,true)));

        // Knot locates the game jar itself; the vanilla jar must simply be
        // present on the classpath for Fabric to find.
        classpath.add(LocalLoaderSupport.client(paths,modpack,clientJar));

        progress.accept("Ensuring natives");
        Path nativesDir = this.paths.nativesDir(modpack.mcVersion);

        progress.accept("Ensuring assets");
        stages.accept(LaunchProgress.stage(LaunchProgress.Stage.ASSETS));
        this.assets.ensureAssets(fabricProfile.mergedJson(), modpack.mcVersion,
                (done, total) -> stages.accept(new LaunchProgress(LaunchProgress.Stage.ASSETS,done,total,false)));

        String mainClass = fabricProfile.mainClass() != null
                ? fabricProfile.mainClass()
                : versionJson.get("mainClass").getAsString();

        // Kept for legacy source compatibility. Official sessions never stage offline skins or CSL.
        if (!(account instanceof MicrosoftAuthService.ValidatedSession)) {
        // Apply the offline account's custom skin locally (resource pack,
        // options.txt activation) and install CustomSkinLoader so OTHER
        // players see it too: CSL resolves skins by username from shared
        // skin services (Ely.by, LittleSkin, Mojang…), and the account's
        // local skin is staged as CSL's LocalSkin override for instant
        // self-visibility. Vanilla has no --resourcePacks CLI flag — the
        // command-line activation used previously was silently ignored.
        String skinPackPath = "";
        String skinSource = account.skinPathOrUrl();
        if (skinSource != null && !skinSource.isBlank()) {
            progress.accept("Applying custom skin");
            try {
                skinPackPath = this.skinPatcher.ensureSkinPack(
                        account.username(), skinSource, clientJar, modpack.mcVersion);
            } catch (Exception e) {
                progress.accept("Custom skin could not be applied (" + e.getMessage() + ")");
            }
            if (!skinPackPath.isEmpty()) {
                try {
                    Path packs = this.paths.modpackDir(modpack.name).resolve("resourcepacks");
                    Files.createDirectories(packs);
                    Path target = packs.resolve(Path.of(skinPackPath).getFileName().toString());
                    // Always refresh: ensureSkinPack rebuilds under <root>/skins
                    // when the skin changes, and the staged copy must follow.
                    Files.copy(Path.of(skinPackPath), target,
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    SkinPatcher.activateSkinPack(this.paths.modpackDir(modpack.name),
                            target.getFileName().toString(), modpack.mcVersion);
                } catch (IOException e) {
                    progress.accept("Custom skin pack could not be staged (" + e.getMessage() + ")");
                }
            }
        } else {
            try {
                SkinPatcher.deactivateSkinPack(this.paths.modpackDir(modpack.name));
            } catch (IOException ignored) {
                // options.txt cleanup is best-effort.
            }
        }
        // Skin visibility for other players (client-side mod, non-fatal).
        this.cslInstaller.ensureInstalled(modpack.mcVersion, modpack.name, progress);
        this.cslInstaller.stageLocalSkin(modpack.name, account.username(), skinSource);
        } else {
            SkinPatcher.deactivateSkinPack(this.paths.modpackDir(modpack.name));
        }

        // In-game Features (pause-menu button: Fullbright/Zoom/Freelook/
        // Toggle Sprint) — bundled mod, non-fatal, modern packs only.


        List<String> command = stripDemoFlag(buildCommand(modpack, account, fabricProfile.mergedJson(),
                classpath, nativesDir, mainClass, javaBinary));
        String commandLine = new SecretRedactor.Scope(account.accessToken()).clean(String.join(" ", command));
        progress.accept("Starting Minecraft");
        stages.accept(LaunchProgress.stage(LaunchProgress.Stage.STARTING));

        // Each modpack gets its own game directory (saves, options, logs).
        Path gameDir = this.paths.modpackDir(modpack.name);
        Files.createDirectories(gameDir);

        ProcessBuilder builder = new ProcessBuilder(command);
        // The launcher owns Centuria activity so in-game RPC cannot override its privacy switches.
        builder.environment().put("CENTURIA_DISCORD_MANAGED","true");
        proxy.configure(builder);
        builder.directory(gameDir.toFile());
        builder.redirectErrorStream(true);
        // The logging configuration contains an environment lookup, never a token on disk.
        builder.environment().put("CENTURIA_LOG_REDACTION_PATTERN",java.util.regex.Pattern.quote(account.accessToken()));
        Process process;
        GameUiBridge bridge = new GameUiBridge(() -> skinStudio.accept(account.uuid()));
        bridge.configure(builder);
        try{process=auth.withLaunchPermission((MicrosoftAuthService.ValidatedSession)account,builder::start);}
        catch(IOException ex){bridge.close();throw ex;}catch(Exception ex){bridge.close();throw new IOException("Unable to start the authenticated game");}
        LIVE_GAMES.add(process);
        process.onExit().whenComplete((exited, failure) -> {LIVE_GAMES.remove(process);bridge.close();});
        SecretRedactor.Scope redaction=new SecretRedactor.Scope(account.accessToken());

        Thread logPump = new Thread(() -> {
            try (var reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    logLines.accept(redaction.clean(line));
                }
            } catch (IOException ignored) {
                // Stream ends when the process dies.
            } finally { redaction.close(); }
        }, "centuria-game-log");
        logPump.setDaemon(true);
        logPump.start();

        return new LaunchHandle(process, commandLine);
    }

    // ------------------------------------------------------------------
    // Command construction
    // ------------------------------------------------------------------

    static boolean usesFabric(Modpack pack)throws IOException {
        if("fabric".equals(pack.loader))return true;
        if(ModLoaderResolver.supported(pack.loader))return false;
        throw new IOException("Unsupported mod loader: "+pack.loader);
    }
    FabricResolver.FabricProfile loaderProfile(Modpack pack,JsonObject vanilla,Consumer<String> progress,Consumer<LaunchProgress> stages)throws IOException,InterruptedException {
        usesFabric(pack);
        if(!"vanilla".equals(pack.loader)){progress.accept("Resolving "+pack.loader+" "+pack.loaderVersion);stages.accept(LaunchProgress.stage(LaunchProgress.Stage.FABRIC));}
        return new ModLoaderResolver(paths).resolve(pack,vanilla,progress);
    }

    private static Path gameLogConfiguration(Path gameDir)throws IOException {
        Path directory=gameDir.resolve("config");Files.createDirectories(directory);
        Path target=directory.resolve("centuria-auth-log4j.xml");
        try(var input=MinecraftLaunchEngine.class.getResourceAsStream("/auth/game-log4j.xml")){
            if(input==null)throw new IOException("Secure game logging configuration is missing");
            Files.copy(input,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        return target.toAbsolutePath();
    }

    private List<String> buildCommand(Modpack modpack, Account account,
                                      JsonObject versionJson, List<Path> classpath,
                                      Path nativesDir, String mainClass,
                                      String javaBinary) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(javaBinary);
        command.addAll(LocalLoaderSupport.agents(paths,modpack));
        // Heap comes from global launcher settings (Settings tab), not per pack.
        SettingsStore.HeapMemory heap=this.settings.memoryForLaunch();
        command.add("-Xms" + heap.minimumMb() + "M");
        command.add("-Xmx" + heap.maximumMb() + "M");
        Path secureLog=gameLogConfiguration(this.paths.modpackDir(modpack.name));
        command.add("-Dlog4j.configurationFile="+secureLog.toUri());
        command.add("-Dlog4j2.configurationFile="+secureLog.toUri());
        command.add("-Dlog4j2.formatMsgNoLookups=true");

        String classpathString = joinClasspath(classpath);
        String separator = String.valueOf(java.io.File.pathSeparatorChar);

        // --- JVM arguments -------------------------------------------------
        JsonObject arguments = versionJson.has("arguments")
                ? versionJson.getAsJsonObject("arguments") : null;
        if (arguments != null && arguments.has("jvm")) {
            // Modern (1.13+) format: rules-filtered templates.
            Map<String, String> vars = jvmVars(nativesDir, classpathString,
                    separator, modpack);
            for (JsonElement element : arguments.getAsJsonArray("jvm")) {
                addConditional(element, vars, command);
            }
            // Vanilla's jvm args end with -cp ${classpath}; ensure it exists
            // even if Mojang's metadata ever changes shape.
            if (!command.contains("-cp") && !command.contains("-classpath")) {
                command.add("-cp");
                command.add(classpathString);
            }
        } else {
            // Legacy (1.8.9) format: fixed JVM skeleton + natives + -cp.
            command.add("-Djava.library.path=" + nativesDir.toAbsolutePath());
            command.add("-cp");
            command.add(classpathString);
        }
        if (Os.current() == Os.MACOS) {
            command.add("-XstartOnFirstThread");
        }

        // --- main class ----------------------------------------------------
        command.add(mainClass);
        int gameStart=command.size();

        // --- game arguments -------------------------------------------------
        Map<String, String> gameVars = gameVars(modpack, account, versionJson);
        if (arguments != null && arguments.has("game")) {
            for (JsonElement element : arguments.getAsJsonArray("game")) {
                addConditional(element, gameVars, command);
            }
        } else {
            String legacy = versionJson.has("minecraftArguments")
                    ? versionJson.get("minecraftArguments").getAsString() : "";
            for (String token : legacy.split("\\s+")) {
                if (!token.isBlank()) {
                    command.add(substitute(token, gameVars));
                }
            }
        }
        // Guarantee verified identity args even on version metadata missing them.
        forceFlag(command, gameStart, "--username", account.username());
        forceFlag(command, gameStart, "--uuid", account.uuid());
        forceFlag(command, gameStart, "--accessToken", account.accessToken());
        forceFlag(command, gameStart, "--userType", "msa");
        forceFlag(command,gameStart,"--gameDir",paths.modpackDir(modpack.name).toAbsolutePath().toString());
        forceFlag(command,gameStart,"--assetsDir",versionJson.toString().contains("${game_assets}")?gameVars.get("game_assets"):paths.assetsDir().toAbsolutePath().toString());
        if(command.subList(gameStart,command.size()).stream().anyMatch(v->v.equals("--session")||v.startsWith("--session=")))forceFlag(command,gameStart,"--session",gameVars.get("auth_session"));
        if(command.subList(gameStart,command.size()).stream().anyMatch(v->v.equals("--clientId")||v.startsWith("--clientId=")))forceFlag(command,gameStart,"--clientId",gameVars.get("clientid"));
        if(command.subList(gameStart,command.size()).stream().anyMatch(v->v.equals("--xuid")||v.startsWith("--xuid=")))forceFlag(command,gameStart,"--xuid",gameVars.get("auth_xuid"));
        // Skin-pack activation deliberately does NOT happen here: vanilla
        // Minecraft has no --resourcePacks command-line flag (it is silently
        // ignored). The pack is selected by writing options.txt before the
        // process starts — see SkinPatcher.activateSkinPack.
        return command;
    }

    private Map<String, String> jvmVars(Path nativesDir, String classpath, String separator, Modpack modpack) {
        return Map.of(
                "natives_directory", nativesDir.toAbsolutePath().toString(),
                "launcher_name", "CenturiaLauncher",
                "launcher_version", "1.0.0",
                "classpath", classpath,
                "classpath_separator", separator,
                "library_directory", this.paths.librariesDir().toAbsolutePath().toString(),
                "version_name", modpack.mcVersion);
    }

    private Map<String, String> gameVars(Modpack modpack, Account account, JsonObject versionJson) {
        JsonObject assetIndex = versionJson.has("assetIndex")
                ? versionJson.getAsJsonObject("assetIndex") : null;
        // Map.of caps at 10 pairs — 15 needed here, so ofEntries it is.
        return Map.ofEntries(
                Map.entry("auth_player_name", account.username()),
                Map.entry("version_name", modpack.mcVersion),
                Map.entry("game_directory", this.paths.modpackDir(modpack.name).toAbsolutePath().toString()),
                Map.entry("assets_root", this.paths.assetsDir().toAbsolutePath().toString()),
                Map.entry("assets_index_name", assetIndex != null && assetIndex.has("id")
                        ? assetIndex.get("id").getAsString() : "legacy"),
                Map.entry("auth_uuid", account.uuid()),
                Map.entry("auth_access_token", account.accessToken()),
                Map.entry("auth_session", "token:"+account.accessToken()+":"+account.uuid()),
                Map.entry("game_assets", this.paths.assetsDir().resolve("virtual").resolve(AssetDownloader.assetIndexId(versionJson)).toAbsolutePath().toString()),
                Map.entry("user_type", "msa"),
                Map.entry("user_properties", "{}"),
                Map.entry("auth_xuid", account instanceof MicrosoftAuthService.ValidatedSession session?session.xuid():""),
                Map.entry("clientid", account instanceof MicrosoftAuthService.ValidatedSession session?session.clientId():""),
                Map.entry("version_type", versionJson.has("type") ? versionJson.get("type").getAsString() : "release"),
                Map.entry("resolution_width", "1920"),
                Map.entry("resolution_height", "1080"));
    }

    /**
     * Adds one {@code arguments} element: a plain string, or an object with
     * {@code rules} + {@code value} (string or array). Rules follow the same
     * os/arch shape as library rules.
     */
    private void addConditional(JsonElement element, Map<String, String> vars, List<String> out) {
        if (element.isJsonPrimitive()) {
            out.add(substitute(element.getAsString(), vars));
            return;
        }
        JsonObject object = element.getAsJsonObject();
        if (object.has("rules") && !rulesMatch(object.getAsJsonArray("rules"))) {
            return;
        }
        JsonElement value = object.get("value");
        if (value.isJsonArray()) {
            for (JsonElement item : value.getAsJsonArray()) {
                out.add(substitute(item.getAsString(), vars));
            }
        } else {
            out.add(substitute(value.getAsString(), vars));
        }
    }

    private boolean rulesMatch(JsonArray rules) {
        boolean allowed = false;
        for (JsonElement element : rules) {
            JsonObject rule = element.getAsJsonObject();
            String action = rule.get("action").getAsString();
            boolean matches = true;
            if (rule.has("os")) {
                JsonObject osRule = rule.getAsJsonObject("os");
                if (osRule.has("name")
                        && !osRule.get("name").getAsString().equals(Os.current().mojangName())) {
                    matches = false;
                }
                if (matches && osRule.has("arch")
                        && !osRule.get("arch").getAsString().equals(Os.current().bits())) {
                    matches = false;
                }
            }
            // Feature rules are OPT-IN: a required feature we do not support
            // disables the rule. This keeps the vanilla
            // "is_demo_user → --demo" template permanently OFF (previously
            // an unchecked rule fell through as matching, launching Demo
            // Mode on every start).
            if (matches && rule.has("features")) {
                JsonObject features = rule.getAsJsonObject("features");
                for (Map.Entry<String, JsonElement> feature : features.entrySet()) {
                    if (!SUPPORTED_FEATURES.contains(feature.getKey())) {
                        matches = false;
                        break;
                    }
                }
            }
            if (matches) {
                allowed = "allow".equals(action);
            }
        }
        return allowed;
    }

    private static String substitute(String template, Map<String, String> vars) {
        StringBuilder result = new StringBuilder(template.length() + 32);
        int index = 0;
        while (true) {
            int start = template.indexOf("${", index);
            if (start < 0) {
                result.append(template, index, template.length());
                return result.toString();
            }
            int end = template.indexOf('}', start);
            if (end < 0) {
                result.append(template, index, template.length());
                return result.toString();
            }
            result.append(template, index, start);
            String key = template.substring(start + 2, end);
            result.append(vars.getOrDefault(key, ""));
            index = end + 1;
        }
    }

    /**
     * Hard guarantee that the vanilla game is never started in Demo Mode:
     * removes the flag and its value tail should any metadata ever place it
     * on the command line (defense in depth on top of the rules engine).
     */
    private static List<String> stripDemoFlag(List<String> command) {
        List<String> cleaned = new ArrayList<>(command.size());
        for (int i = 0; i < command.size(); i++) {
            String token = command.get(i);
            if ("--demo".equals(token)) {
                continue; // a valueless flag; just drop it
            }
            cleaned.add(token);
        }
        return cleaned;
    }

    private static void forceFlag(List<String> command,int start,String flag,String value) {
        for(int i=command.size()-1;i>=start;i--)if(command.get(i).equals(flag)||command.get(i).startsWith(flag+"=")){
            if(command.get(i).equals(flag)&&i+1<command.size()&&!command.get(i+1).startsWith("--"))command.remove(i+1);command.remove(i);
        }
        command.add(flag);command.add(value);
    }

    private static String joinClasspath(List<Path> files) {
        StringBuilder builder = new StringBuilder();
        for (Path file : files) {
            if (builder.length() > 0) {
                builder.append(java.io.File.pathSeparatorChar);
            }
            builder.append(file.toAbsolutePath());
        }
        return builder.toString();
    }
}
