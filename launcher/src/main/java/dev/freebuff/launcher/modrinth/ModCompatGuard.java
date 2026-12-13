package dev.freebuff.launcher.modrinth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import dev.freebuff.launcher.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Keeps a modpack's {@code mods/} directory mutually compatible before the
 * game starts — the same automatic housekeeping Modrinth's app performs when
 * it installs mods, applied to whatever is already on disk (including jars
 * the user dropped in by hand).
 *
 * <p>The pass is belt-and-braces:</p>
 *
 * <ol>
 *   <li><b>Local manifests</b> ({@code fabric.mod.json} inside each jar):
 *       duplicate mod ids (two builds of the same mod) are reduced to the
 *       newest build; jars whose declared {@code minecraft} range rejects
 *       the pack's version are removed from the load.</li>
 *   <li><b>Modrinth identification</b> (SHA-1 lookup via
 *       {@code /v2/version_files}): every known jar is checked against the
 *       pack's Minecraft version + loader. A stale build is replaced by the
 *       newest compatible one; if no compatible build exists, the jar is
 *       disabled instead of crashing the game.</li>
 *   <li><b>Dependency completion</b>: required dependencies declared by the
 *       installed versions ({@link DependencyResolver}) are installed when
 *       missing, so Fabric API and friends are never left behind.</li>
 *   <li><b>Conflict reporting</b>: unresolved or declared conflicts
 *       ({@code breaks}) are reported on the launcher console.</li>
 * </ol>
 *
 * <p>Nothing is deleted: incompatible jars move to {@code disabled_mods/}
 * (same convention as the Features tab). The whole pass is best-effort and
 * skipped when nothing changed since the last successful check, so normal
 * launches stay offline and fast.</p>
 */
public final class ModCompatGuard {

    private static final Logger LOG = LoggerFactory.getLogger(ModCompatGuard.class);

    /** Guard markers live beside {@code mods/}, not inside it. */
    private static final String MARKER_FILE = ".centuria-modcheck";

    private final ModrinthService modrinth;
    private final LauncherPaths paths;
    private final ModpackManager modpacks;

    public ModCompatGuard(ModrinthService modrinth, LauncherPaths paths,
                          ModpackManager modpacks) {
        this.modrinth = modrinth;
        this.paths = paths;
        this.modpacks = modpacks;
    }

    /** Outcome of one compatibility pass. */
    public record Report(int installed, int replaced, int disabled, List<String> notes) {

        public boolean changed() {
            return this.installed + this.replaced + this.disabled > 0;
        }
    }

    /**
     * Makes {@code pack}'s mods directory coherent for its Minecraft
     * version + loader. Blocking; call from a worker thread.
     *
     * @param progress receives one human-readable line per change
     */
    public Report ensureCompatible(Modpack pack, Consumer<String> progress)
            throws IOException, InterruptedException {
        Path modsDir = this.paths.modpackModsDir(pack.name);
        Files.createDirectories(modsDir);
        List<Path> jars = listJars(modsDir);
        Path marker = this.paths.modpackDir(pack.name).resolve(MARKER_FILE);
        if (jars.isEmpty()) {
            Files.deleteIfExists(marker);
            return new Report(0, 0, 0, List.of());
        }

        String signature = signature(pack, jars);
        if (matchesMarker(marker, signature)) {
            progress.accept("Mods already verified for " + pack.mcVersion);
            return new Report(0, 0, 0, List.of());
        }

        int installed = 0;
        int replaced = 0;
        int disabled = 0;
        List<String> notes = new ArrayList<>();

        // --- 1) local fabric.mod.json metadata ---------------------------
        Map<Path, JsonObject> metas = new LinkedHashMap<>();
        for (Path jar : jars) {
            JsonObject meta = readFabricMeta(jar);
            if (meta != null) {
                metas.put(jar, meta);
            }
        }

        // Duplicate mod ids: keep the newest build, disable the rest.
        Map<String, List<Path>> byId = new LinkedHashMap<>();
        for (var entry : metas.entrySet()) {
            String id = str(entry.getValue(), "id");
            if (!id.isBlank()) {
                byId.computeIfAbsent(id, key -> new ArrayList<>()).add(entry.getKey());
            }
        }
        Set<Path> dropped = new HashSet<>();
        for (var entry : byId.entrySet()) {
            if (entry.getValue().size() < 2) {
                continue;
            }
            List<Path> builds = new ArrayList<>(entry.getValue());
            builds.sort(Comparator.comparing(
                    (Path jar) -> str(metas.get(jar), "version"),
                    VersionRange::cmp).reversed());
            Path keep = builds.get(0);
            for (Path duplicate : builds.subList(1, builds.size())) {
                disable(pack, duplicate, "duplicate of " + keep.getFileName(), progress);
                dropped.add(duplicate);
                disabled++;
            }
        }
        if (!dropped.isEmpty()) {
            jars.removeIf(dropped::contains);
            metas.keySet().removeIf(dropped::contains);
        }

        // --- 2) Modrinth identification by file hash ---------------------
        Map<Path, ModrinthModels.ModrinthVersion> versions = new LinkedHashMap<>();
        Map<Path, String> projectIds = new LinkedHashMap<>();
        if (!jars.isEmpty()) {
            progress.accept("Checking installed mods against Modrinth");
            try {
                identify(jars, versions, projectIds);
            } catch (IOException e) {
                // Offline / API failure: local checks still run below.
                notes.add("Modrinth lookup unavailable (" + e.getMessage() + ")");
            }
        }

        // Stale builds: replace with a compatible one, or disable.
        for (Path jar : new ArrayList<>(jars)) {
            ModrinthModels.ModrinthVersion version = versions.get(jar);
            JsonObject meta = metas.get(jar);
            if (version != null) {
                boolean compatible = version.gameVersions().contains(pack.mcVersion)
                        && (version.loaders().isEmpty() || version.loaders().contains(pack.loader));
                if (compatible) {
                    continue;
                }
            } else {
                String declared = dependsMap(meta).getOrDefault("minecraft", "");
                if (declared.isBlank() || VersionRange.matches(declared, pack.mcVersion)) {
                    continue;
                }
            }

            String label = jar.getFileName().toString();
            String projectId = projectIds.get(jar);
            boolean fixed = false;
            if (projectId != null && !projectId.isBlank()) {
                try {
                    ModrinthModels.ModrinthVersion replacement =
                            this.modrinth.latestCompatible(projectId, pack.mcVersion, pack.loader);
                    ModrinthModels.ModrinthFile file = ModrinthService.primaryFile(replacement);
                    progress.accept("Updating " + label + " → " + replacement.versionNumber());
                    Path target = modsDir.resolve(file.filename());
                    ModrinthService.download(file, target, null);
                    dropTarget(modsDir, target, jar);
                    jars.remove(jar);
                    jars.add(target);
                    metas.remove(jar);
                    replaceMeta(metas, target);
                    versions.remove(jar);
                    projectIds.remove(jar);
                    versions.put(target, replacement);
                    projectIds.put(target, projectId);
                    replaced++;
                    fixed = true;
                } catch (IOException e) {
                    notes.add(label + ": no build for Minecraft " + pack.mcVersion
                            + " (" + e.getMessage() + ")");
                }
            }
            if (!fixed) {
                disable(pack, jar, "incompatible with Minecraft " + pack.mcVersion, progress);
                jars.remove(jar);
                metas.remove(jar);
                versions.remove(jar);
                projectIds.remove(jar);
                disabled++;
            }
        }

        // --- 3) required dependencies -------------------------------------
        Set<String> presentProjects = new HashSet<>(projectIds.values());
        Set<String> presentFiles = new LinkedHashSet<>();
        for (Path jar : jars) {
            presentFiles.add(jar.getFileName().toString().toLowerCase());
        }
        LinkedHashSet<String> required = new LinkedHashSet<>();
        for (ModrinthModels.ModrinthVersion version : versions.values()) {
            for (ModrinthModels.ModrinthDependency dep : version.dependencies()) {
                if ("required".equalsIgnoreCase(dep.dependencyType())
                        && !dep.projectId().isBlank()) {
                    required.add(dep.projectId());
                }
            }
        }
        if (!required.isEmpty()) {
            progress.accept("Checking required mod dependencies");
        }
        for (String dependency : required) {
            if (presentProjects.contains(dependency)) {
                continue;
            }
            try {
                DependencyResolver.Closure closure = new DependencyResolver(this.modrinth)
                        .resolve(dependency, pack.mcVersion, pack.loader,
                                new ArrayList<>(presentFiles));
                for (DependencyResolver.Resolved resolved : closure.missing()) {
                    ModrinthService.download(resolved.file(),
                            modsDir.resolve(resolved.file().filename()), null);
                    Path installedJar = modsDir.resolve(resolved.file().filename());
                    presentFiles.add(resolved.file().filename().toLowerCase());
                    versions.put(installedJar, resolved.version());
                    projectIds.put(installedJar, resolved.projectId());
                    presentProjects.add(resolved.projectId());
                    jars.add(installedJar);
                    replaceMeta(metas, installedJar);
                    notes.add("installed " + resolved.file().filename());
                    installed++;
                }
                presentProjects.add(dependency);
                for (String problem : closure.problems()) {
                    notes.add("dependency: " + problem);
                }
            } catch (IOException e) {
                notes.add("missing dependency " + dependency + " (" + e.getMessage() + ")");
            }
        }

        // --- 4) declared conflicts / missing local deps -------------------
        Set<String> installedIds = new HashSet<>();
        for (JsonObject meta : metas.values()) {
            installedIds.add(str(meta, "id"));
        }
        for (var entry : metas.entrySet()) {
            String label = entry.getKey().getFileName().toString();
            for (var dep : dependsMap(entry.getValue()).entrySet()) {
                String id = dep.getKey();
                if (isPlatformDependency(id) || installedIds.contains(id)) {
                    continue;
                }
                if (versions.containsKey(entry.getKey())) {
                    continue; // Modrinth metadata already covered its tree
                }
                notes.add(label + " requires " + id + " (not installed)");
            }
            for (String broken : breaksMap(entry.getValue()).keySet()) {
                if (installedIds.contains(broken)) {
                    notes.add(label + " declares a conflict with " + broken);
                }
            }
        }

        if (installed + replaced + disabled > 0) {
            this.modpacks.refreshMods(pack);
        }
        writeMarker(marker, signature(pack, listJars(modsDir)));

        if (installed + replaced + disabled > 0) {
            progress.accept("Mod compatibility: " + installed + " dependency(ies) installed, "
                    + replaced + " updated, " + disabled + " disabled");
        } else {
            progress.accept("Mod compatibility: OK (" + jars.size() + " mods)");
        }
        // Keep the console readable: the first problems matter most.
        for (int i = 0; i < Math.min(notes.size(), 20); i++) {
            progress.accept("  - " + notes.get(i));
        }
        if (notes.size() > 20) {
            progress.accept("  - … and " + (notes.size() - 20) + " more");
        }
        LOG.info("Mod compatibility pass for '{}': {} installed, {} replaced, {} disabled",
                pack.name, installed, replaced, disabled);
        return new Report(installed, replaced, disabled, notes);
    }

    // ------------------------------------------------------------------
    // Modrinth lookup
    // ------------------------------------------------------------------

    private void identify(List<Path> jars,
                          Map<Path, ModrinthModels.ModrinthVersion> versions,
                          Map<Path, String> projectIds)
            throws IOException, InterruptedException {
        Map<String, Path> byHash = new LinkedHashMap<>();
        for (Path jar : jars) {
            byHash.put(ModrinthService.sha1(jar), jar);
        }
        JsonObject response = this.modrinth.versionFiles(new ArrayList<>(byHash.keySet()));
        for (var entry : response.entrySet()) {
            Path jar = byHash.get(entry.getKey());
            if (jar == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            JsonObject body = entry.getValue().getAsJsonObject();
            versions.put(jar, ModrinthService.parseVersion(body));
            String projectId = str(body, "project_id");
            if (!projectId.isBlank()) {
                projectIds.put(jar, projectId);
            }
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static List<Path> listJars(Path modsDir) throws IOException {
        List<Path> jars = new ArrayList<>();
        try (var stream = Files.list(modsDir)) {
            stream.filter(path -> Files.isRegularFile(path)
                            && path.getFileName().toString().toLowerCase().endsWith(".jar"))
                    .sorted()
                    .forEach(jars::add);
        }
        return jars;
    }

    /** Moves a jar into {@code disabled_mods/} (never deletes mod data). */
    private void disable(Modpack pack, Path jar, String reason, Consumer<String> progress)
            throws IOException {
        Path disabledDir = this.paths.modpackDir(pack.name).resolve("disabled_mods");
        Files.createDirectories(disabledDir);
        Path target = disabledDir.resolve(jar.getFileName().toString());
        Files.move(jar, target, StandardCopyOption.REPLACE_EXISTING);
        progress.accept("Disabled " + jar.getFileName() + " (" + reason + ")");
    }

    /** Removes the old build after its replacement landed (same file = no-op). */
    private static void dropTarget(Path modsDir, Path target, Path old) throws IOException {
        if (!target.equals(old)) {
            Files.deleteIfExists(old);
        }
    }

    private static void replaceMeta(Map<Path, JsonObject> metas, Path jar) {
        JsonObject meta = readFabricMeta(jar);
        if (meta != null) {
            metas.put(jar, meta);
        }
    }

    /** Reads {@code fabric.mod.json} from a jar (null for non-Fabric jars). */
    private static JsonObject readFabricMeta(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                JsonElement parsed = Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static Map<String, String> dependsMap(JsonObject meta) {
        return versionMap(meta, "depends");
    }

    private static Map<String, String> breaksMap(JsonObject meta) {
        return versionMap(meta, "breaks");
    }

    private static Map<String, String> versionMap(JsonObject meta, String key) {
        Map<String, String> map = new LinkedHashMap<>();
        if (meta == null || !meta.has(key) || !meta.get(key).isJsonObject()) {
            return map;
        }
        for (var entry : meta.getAsJsonObject(key).entrySet()) {
            JsonElement value = entry.getValue();
            String spec = "*";
            if (value.isJsonArray()) {
                JsonArray array = value.getAsJsonArray();
                spec = array.isEmpty() ? "*" : array.get(0).getAsString();
            } else if (value.isJsonPrimitive()) {
                spec = value.getAsString();
            }
            map.put(entry.getKey(), spec);
        }
        return map;
    }

    /** Pseudo-dependencies provided by the loader / Minecraft itself. */
    private static boolean isPlatformDependency(String id) {
        return "minecraft".equals(id) || "java".equals(id)
                || "fabricloader".equals(id) || "fabric-api".equals(id)
                || "fabric".equals(id) || "quilt_loader".equals(id);
    }

    /** Content signature of the mods directory + target environment. */
    private static String signature(Modpack pack, List<Path> jars) {
        StringBuilder builder = new StringBuilder()
                .append(pack.mcVersion).append('|').append(pack.loader).append('\n');
        for (Path jar : jars) {
            try {
                builder.append(jar.getFileName()).append('|')
                        .append(Files.size(jar)).append('|')
                        .append(Files.getLastModifiedTime(jar).toMillis()).append('\n');
            } catch (IOException ignored) {
                builder.append(jar.getFileName()).append("|?\n");
            }
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(
                    digest.digest(builder.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            return builder.toString();
        }
    }

    private static boolean matchesMarker(Path marker, String signature) {
        if (!Files.isRegularFile(marker)) {
            return false;
        }
        try {
            return signature.equals(Files.readString(marker, StandardCharsets.UTF_8).trim());
        } catch (IOException e) {
            return false;
        }
    }

    private static void writeMarker(Path marker, String signature) {
        try {
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, signature, StandardCharsets.UTF_8);
        } catch (IOException e) {
            // A missing marker only means the next launch re-checks.
        }
    }

    private static String str(JsonObject object, String key) {
        return object != null && object.has(key) && !object.get(key).isJsonNull()
                && object.get(key).isJsonPrimitive()
                ? object.get(key).getAsString() : "";
    }
}
