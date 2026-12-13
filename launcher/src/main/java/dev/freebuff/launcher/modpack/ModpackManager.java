package dev.freebuff.launcher.modpack;

import com.google.gson.reflect.TypeToken;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Json;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Owns the modpack registry ({@code modpacks.json}) and the per-pack
 * directories ({@code modpacks/<name>/mods}). Synchronized — the UI calls
 * from the FX thread, the Modrinth installer from worker threads.
 *
 * <p>This replaces the legacy {@code profiles.json} system: a modpack is
 * the launcher's only launchable unit.</p>
 */
public final class ModpackManager {

    private static final Type LIST_TYPE =
            TypeToken.getParameterized(List.class, Modpack.class).getType();

    private final LauncherPaths paths;
    public LauncherPaths paths() { return this.paths; }
    private final ObservableList<Modpack> modpacks = FXCollections.observableList(new ArrayList<>());

    public ModpackManager(LauncherPaths paths) {
        this.paths = paths;
        this.load();
    }

    private void load() {
        Path file = this.paths.modpacksRegistryFile();
        if (Files.exists(file)) {
            try {
                List<Modpack> loaded = Json.readFile(file, LIST_TYPE);
                if (loaded != null) {
                    // Filter out leftover smoke-test packs: the FeatureSmoke
                    // harness may have been killed mid-run before its own
                    // cleanup — they are never user data.
                    loaded.removeIf(p -> p.name.startsWith("feature-smoke-"));
                    this.modpacks.addAll(loaded);
                    if (loaded.size() != this.modpacks.size()) {
                        this.save();
                    }
                }
            } catch (IOException e) {
                // Corrupt registry: start fresh rather than crash-looping.
                this.modpacks.clear();
            }
        }
        // No default pack: a brand-new install starts EMPTY. The Play tab,
        // launch dialog and Features tab all handle an empty list (hints +
        // disabled launch), and the Modpacks tab offers "New Modpack".
    }

    /** Persists the registry. */
    public synchronized void save() {
        try {
            Json.writeFile(this.paths.modpacksRegistryFile(), new ArrayList<>(this.modpacks));
        } catch (IOException e) {
            throw new RuntimeException("Could not save modpacks.json", e);
        }
    }

    /** @return the observable modpack list (views + popup listen to this). */
    public ObservableList<Modpack> modpacks() {
        return this.modpacks;
    }

    public synchronized Modpack preferred() {
        return modpacks.stream().filter(BundledPacks::eligible).filter(p -> p.preferred).findFirst().orElseGet(() ->
                modpacks.stream().filter(BundledPacks::eligible).max(java.util.Comparator.comparingLong(p -> p.lastPlayed)).orElse(null));
    }

    public synchronized void select(Modpack pack) {
        if (pack == null) return;
        visit(pack);if(pack.preferred)return;
        modpacks.forEach(p -> p.preferred = p == pack);
        save();
    }

    public synchronized void visit(Modpack pack){if(BundledPacks.suggested(pack)&&!pack.presetVisited){pack.presetVisited=true;save();}}

    public synchronized void pin(Modpack pack) { pack.pinned = !pack.pinned; save(); }

    /** Register an already extracted archive. UI callers commit on the FX thread. */
    public synchronized void registerImported(Modpack pack) {
        if (modpacks.stream().anyMatch(p -> paths.modpackDir(p.name).equals(paths.modpackDir(pack.name))))
            throw new IllegalArgumentException("error.duplicateName");
        modpacks.add(pack);
        try { save(); } catch (RuntimeException failure) { modpacks.remove(pack); throw failure; }
    }

    /** @return the modpack with this exact name, or null. */
    public synchronized Modpack byName(String name) {
        if (name == null) {
            return null;
        }
        for (Modpack modpack : this.modpacks) {
            if (modpack.name.equals(name)) {
                return modpack;
            }
        }
        return null;
    }

    /**
     * Creates a modpack, its mods directory and persists the registry.
     *
     * @throws IllegalArgumentException on blank/duplicate names
     *         (localized via {@code Lang} keys: "error.emptyName",
     *         "error.duplicateName").
     */
    public synchronized Modpack create(String name,String mcVersion,String loaderVersion){return create(name,mcVersion,"fabric",loaderVersion);}
    public synchronized Modpack create(String name,String mcVersion,String loader,String loaderVersion) {
        loader=dev.freebuff.launcher.game.LoaderCatalog.canonical(loader);
        if(!dev.freebuff.launcher.game.LoaderCatalog.compatible(loader,mcVersion))throw new IllegalArgumentException("loaders.incompatibleVersion");
        if(!dev.freebuff.launcher.game.ModLoaderResolver.supported(loader)||mcVersion==null||!mcVersion.matches("[A-Za-z0-9][A-Za-z0-9._+\\-]{0,99}")||(!"vanilla".equals(loader)&&(loaderVersion==null||!loaderVersion.matches("[A-Za-z0-9][A-Za-z0-9._+\\-]{0,119}"))))throw new IllegalArgumentException("error.loaderVersion");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("error.emptyName");
        }
        String trimmed = name.trim();
        if (byName(trimmed) != null) {
            throw new IllegalArgumentException("error.duplicateName");
        }
        Path dir = this.paths.modpackDir(trimmed);
        for (Modpack existing : this.modpacks) {
            if (this.paths.modpackDir(existing.name).equals(dir)) {
                // Different display names sanitizing to the same directory.
                throw new IllegalArgumentException("error.duplicateName");
            }
        }
        Modpack modpack = new Modpack(trimmed, mcVersion, loaderVersion);modpack.loader=loader;
        this.modpacks.add(modpack);
        try {
            Files.createDirectories(this.paths.modpackModsDir(trimmed));
            this.save();
        } catch (IOException e) {
            this.modpacks.remove(modpack);
            throw new RuntimeException("Could not create modpack directory", e);
        }
        return modpack;
    }

    /** Deletes a modpack and (optionally) its directory; persists. */
    public synchronized void delete(Modpack modpack, boolean deleteFiles) throws IOException {
        if(modpack.operation.get()||modpack.busy||modpack.sessionStart>0)throw new IOException("ux.closeGame");
        this.modpacks.remove(modpack);
        this.save();
        if (deleteFiles) {
            Path dir = this.paths.modpackDir(modpack.name);
            if (Files.exists(dir)) {
                deleteRecursively(dir);
            }
        }
    }

    /** Re-reads the pack's mods directory into {@link Modpack#mods},
     *  preserving install timestamps for jars that are still present and
     *  recording first-seen dates for jars added manually. */
    public synchronized void refreshMods(Modpack modpack) throws IOException {
        Path modsDir = this.paths.modpackModsDir(modpack.name);
        List<String> seen = new ArrayList<>();
        if (Files.isDirectory(modsDir)) {
            try (var stream = Files.list(modsDir)) {
                stream.filter(path->Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS)).map(path -> path.getFileName().toString())
                        .filter(name -> name.toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                        .sorted()
                        .forEach(seen::add);
            }
        }
        // One normalized set makes pruning linear instead of scanning the directory list per entry.
        java.util.Set<String> present=new java.util.HashSet<>();
        for(String jar:seen)present.add(jar.toLowerCase());
        List<String> tracked=new ArrayList<>(seen);
        Path disabled=this.paths.modpackDir(modpack.name).resolve("disabled_mods");
        if(Files.isDirectory(disabled)&&!Files.isSymbolicLink(disabled))try(var files=Files.list(disabled)){
            files.filter(p->Files.isRegularFile(p,java.nio.file.LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                .forEach(p->{String name=p.getFileName().toString();tracked.add(name);present.add(name.toLowerCase());});
        }
        boolean changed=!modpack.mods.equals(seen);
        long now=System.currentTimeMillis();
        for(String jar:tracked)if(modpack.modInstalledAt.putIfAbsent(jar.toLowerCase(),now)==null)changed=true;
        if(modpack.modInstalledAt.keySet().removeIf(jar->!present.contains(jar)))changed=true;
        if(!modpack.mods.equals(seen)){modpack.mods.clear();modpack.mods.addAll(seen);}
        if(changed||!Files.isRegularFile(this.paths.modpacksRegistryFile()))this.save();
    }

    /** @return epoch millis the jar was installed into the pack (0 if unknown). */
    public synchronized long installedAt(Modpack modpack, String jarFile) {
        Long at = modpack.modInstalledAt.get(jarFile.toLowerCase());
        return at == null ? 0 : at;
    }

    /** @return the absolute path of an installed mod jar in this pack. */
    public synchronized java.nio.file.Path modsJar(Modpack modpack, String jarFile) {
        return this.paths.modpackModsDir(modpack.name).resolve(jarFile);
    }

    /** Stamps the last-played time and persists (cheap, infrequent). */
    public synchronized void markPlayed(Modpack modpack) {
        modpack.lastPlayed = System.currentTimeMillis();
        this.save();
    }

    /** Starts the pack's playtime clock (before the process is spawned). */
    public synchronized void sessionBegin(Modpack modpack) {
        modpack.sessionBegin();
    }

    /**
     * Folds the open session into the pack's total playtime and persists.
     *
     * @return the session duration that was accumulated
     */
    public synchronized long sessionEnd(Modpack modpack) {
        long delta = modpack.sessionEnd();
        if (delta > 0) {
            this.save();
        }
        return delta;
    }

    /**
     * Renames a modpack: registry key, directory and metadata move with it.
     *
     * @throws IllegalArgumentException on blank name or a name colliding
     *         with another pack's directory (localized Lang keys, matching
     *         {@link #create})
     * @throws IOException when the directory move fails
     */
    public synchronized void rename(Modpack modpack, String newName) throws IOException {
        if(modpack.operation.get()||modpack.busy||modpack.sessionStart>0)throw new IOException("ux.closeGame");
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("error.emptyName");
        }
        String trimmed = newName.trim();
        Path oldDir = this.paths.modpackDir(modpack.name);
        Path newDir = this.paths.modpackDir(trimmed);
        if (oldDir.equals(newDir)) {
            modpack.name = trimmed; // case-only change; no move needed
            this.save();
            return;
        }
        for (Modpack existing : this.modpacks) {
            if (existing != modpack && this.paths.modpackDir(existing.name).equals(newDir)) {
                throw new IllegalArgumentException("error.duplicateName");
            }
        }
        if (Files.exists(oldDir)) {
            Files.createDirectories(newDir.getParent());
            Files.move(oldDir, newDir);
        }
        if(modpack.bannerPath!=null&&!modpack.bannerPath.isBlank()){
            try{Path banner=Path.of(modpack.bannerPath).toAbsolutePath().normalize();
                Path oldRoot=oldDir.toAbsolutePath().normalize();
                if(banner.startsWith(oldRoot))modpack.bannerPath=newDir.toAbsolutePath().normalize().resolve(oldRoot.relativize(banner)).toString();
            }catch(java.nio.file.InvalidPathException ignored){}
        }
        modpack.name = trimmed;
        this.save();
    }

    /** Sets the custom banner path ("") and persists. */
    public synchronized void setBanner(Modpack modpack, String path) {
        modpack.bannerPath = path == null ? "" : path;
        this.save();
    }

    private static void deleteRecursively(Path dir) throws IOException {
        try (var stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    });
        }
    }
}
