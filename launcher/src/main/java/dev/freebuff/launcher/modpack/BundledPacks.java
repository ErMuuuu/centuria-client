package dev.freebuff.launcher.modpack;

import com.google.gson.*;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Offline catalogue; the complete pinned upstream mrpack is installed on activation. */
public final class BundledPacks {
    private static final String ID = "performance-v1";
    private static final int REVISION = 2;
    private static final String OLD_LITHIUM = "lithium-fabric-0.26.6+mc26.3.jar";
    private static final String OLD_HASH = "4c607a6088867b424d3b1ada329dc073090c617f85ca4eb8311bf415e57a499d4c0b02d6fbe3a54cadbe57b36cca6e16871371982dc4316bf37075fa95558403";
    private BundledPacks() {}
    public static boolean suggested(Modpack pack) { return pack != null && ID.equals(pack.presetId); }
    public static boolean eligible(Modpack pack) { return pack != null && (!suggested(pack) || pack.presetVisited); }
    public static boolean needsPreparation(Modpack pack) {
        return suggested(pack) && (!pack.presetReady || pack.presetRevision < REVISION);
    }
    static JsonObject manifest() throws IOException {
        try (var input = BundledPacks.class.getResourceAsStream("/presets/performance.json")) {
            if (input == null) throw new IOException("preset.failed");
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException failure) { throw new IOException("preset.failed"); }
    }
    public static synchronized void ensure(ModpackManager manager) throws IOException {
        Path marker = manager.paths().root().resolve("bundled-packs.json");
        if (Files.exists(marker)) return;
        Path registry = manager.paths().modpacksRegistryFile();
        if (Files.exists(registry)) try {
            if (!Json.parseFile(registry).isJsonArray()) throw new IOException("preset.failed");
        } catch (RuntimeException malformed) { throw new IOException("preset.failed"); }
        if (manager.modpacks().stream().noneMatch(BundledPacks::suggested)) {
            JsonObject spec = manifest(); String name = spec.get("name").getAsString(), base = name; int suffix = 2;
            while (manager.byName(name) != null || Files.exists(manager.paths().modpackDir(name))) name = base + " " + suffix++;
            Modpack pack = new Modpack(name, spec.get("minecraft").getAsString(), spec.get("fabric").getAsString());
            pack.pinned = true; pack.presetId = ID; manager.registerImported(pack);
        }
        Files.createDirectories(marker.getParent()); Json.writeFile(marker, Map.of("performanceV1", true));
    }
    public interface Fetch { byte[] get(String url, int expected) throws IOException, InterruptedException; }
    public static void prepare(ModpackManager manager, Modpack pack) throws IOException, InterruptedException {
        prepare(manager, pack, Http::getBytes);
    }
    public static void prepare(ModpackManager manager, Modpack pack, Fetch fetch) throws IOException, InterruptedException {
        if (!needsPreparation(pack)) return;
        synchronized (pack) {
            if (!needsPreparation(pack)) return;
            if (pack.sessionStart > 0) throw new IOException("ux.closeGame");
            JsonObject spec = manifest();
            if (!pack.mcVersion.equals(spec.get("minecraft").getAsString()) || !"fabric".equals(pack.loader)
                    || !pack.loaderVersion.equals(spec.get("fabric").getAsString())) throw new IOException("preset.version");
            Path root = manager.paths().modpackDir(pack.name).toAbsolutePath().normalize();
            ordinary(root, root); Files.createDirectories(root);
            Path work = Files.createTempDirectory(root, ".centuria-preset-");
            List<Path> committed = new ArrayList<>(); Map<Path,Path> backups = new LinkedHashMap<>();
            List<String> previousMods = new ArrayList<>(pack.mods);
            Map<String,Long> previousTimes = new HashMap<>(pack.modInstalledAt);
            boolean previousReady = pack.presetReady, success = false; int previousRevision = pack.presetRevision;
            try {
                JsonObject upstream = spec.getAsJsonObject("upstream");
                String url = upstream.get("url").getAsString(); int size = upstream.get("size").getAsInt();
                URI archiveUri = URI.create(url); MrpackImporter.validateUrl(archiveUri, false);
                if (!"cdn.modrinth.com".equals(archiveUri.getHost()) || size < 1 || size > 2 * 1024 * 1024) throw new IOException("preset.failed");
                byte[] archive = fetch.get(url, size);
                if (archive.length != size || !hash(archive).equalsIgnoreCase(upstream.get("sha512").getAsString())) throw new IOException("preset.hash");
                Path archivePath = work.resolve("upstream.mrpack"); Files.write(archivePath, archive);
                LauncherPaths temporaryPaths = new LauncherPaths(work.resolve("import"));
                ModpackManager temporary = new ModpackManager(temporaryPaths);
                Map<String,Integer> sizes = new HashMap<>();
                MrpackImporter importer = new MrpackImporter(temporary, uri -> {
                    Integer expected = sizes.get(uri.toString());
                    if (expected == null) throw new IOException("preset.failed");
                    try { return new ByteArrayInputStream(fetch.get(uri.toString(), expected)); }
                    catch (InterruptedException cancelled) { Thread.currentThread().interrupt(); throw new InterruptedIOException("mrpack.cancelled"); }
                });
                MrpackImporter.Plan plan = importer.inspect(archivePath);
                if (!plan.minecraft().equals(pack.mcVersion) || !plan.fabric().equals(pack.loaderVersion)) throw new IOException("preset.version");
                for (var file : plan.files()) {
                    if (file.size() < 1 || file.size() > 128 * 1024 * 1024) throw new IOException("preset.failed");
                    for (URI download : file.downloads()) sizes.put(download.toString(), Math.toIntExact(file.size()));
                }
                importer.importPack(plan, "payload", null, null); // Include all optional client files too.
                Path payload = temporaryPaths.modpackDir("payload");
                // Only the exact old Centuria-pinned Lithium binary is retired automatically.
                boolean oldDisabled = false;
                for (String folder : List.of("mods", "disabled_mods")) {
                    Path old = root.resolve(folder).resolve(OLD_LITHIUM); ordinary(root, old);
                    if (Files.exists(old, LinkOption.NOFOLLOW_LINKS)) {
                        if (!Files.isRegularFile(old) || !hash(old).equals(OLD_HASH) || !backups.isEmpty()) throw new IOException("preset.conflict");
                        backups.put(old, work.resolve("legacy-lithium.jar")); oldDisabled = folder.equals("disabled_mods");
                    }
                }
                Map<String,Path> incomingMods = modIds(payload.resolve("mods"));
                Set<Path> replaced = backups.keySet();
                for (String folder : List.of("mods", "disabled_mods")) {
                    Path directory = root.resolve(folder); ordinary(root, directory);
                    for (var existing : modIds(directory).entrySet()) {
                        Path incoming = incomingMods.get(existing.getKey());
                        if (incoming != null && !replaced.contains(existing.getValue())
                                && !existing.getValue().getFileName().equals(incoming.getFileName())) throw new IOException("preset.conflict");
                    }
                }
                Map<Path,Path> additions = new LinkedHashMap<>();
                try (var files = Files.walk(payload)) {
                    for (Path source : files.filter(Files::isRegularFile).sorted().toList()) {
                        Path relative = payload.relativize(source), target = root.resolve(relative);
                        if (relative.getNameCount() == 2 && relative.startsWith("mods")) {
                            Path disabled = root.resolve("disabled_mods").resolve(source.getFileName()); ordinary(root, disabled);
                            if (Files.exists(disabled, LinkOption.NOFOLLOW_LINKS) || (oldDisabled && source.equals(incomingMods.get("lithium")))) target = disabled;
                        }
                        ordinary(root, target);
                        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                            if (!Files.isRegularFile(target) || Files.mismatch(source, target) != -1) throw new IOException("preset.conflict");
                        } else additions.put(source, target);
                    }
                }
                interrupted();
                for (var entry : backups.entrySet()) Files.move(entry.getKey(), entry.getValue());
                for (var entry : additions.entrySet()) {
                    interrupted(); Files.createDirectories(entry.getValue().getParent());
                    Files.move(entry.getKey(), entry.getValue()); committed.add(entry.getValue());
                }
                pack.presetReady = true; pack.presetRevision = REVISION;
                manager.refreshMods(pack); manager.save(); success = true;
            } catch (RuntimeException failure) { throw new IOException("preset.failed"); }
            catch (IOException failure) {
                if ("mrpack.integrity".equals(failure.getMessage())) throw new IOException("preset.hash");
                if (failure.getMessage() != null && failure.getMessage().startsWith("mrpack.")) throw new IOException("preset.failed");
                throw failure;
            } finally {
                if (!success) {
                    for (Path file : committed) Files.deleteIfExists(file);
                    for (var entry : backups.entrySet()) if (Files.exists(entry.getValue())) Files.move(entry.getValue(), entry.getKey());
                    pack.presetReady = previousReady; pack.presetRevision = previousRevision;
                    pack.mods.clear(); pack.mods.addAll(previousMods);
                    pack.modInstalledAt.clear(); pack.modInstalledAt.putAll(previousTimes);
                    // refreshMods can persist before a subsequent registry write fails.
                    if (!committed.isEmpty()) try { manager.save(); } catch (RuntimeException ignored) {}
                }
                try (var files = Files.walk(work)) {
                    for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                }
            }
        }
    }
    private static void interrupted() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
    }
    private static void ordinary(Path root, Path target) throws IOException {
        if (!target.startsWith(root)) throw new IOException("preset.failed");
        for (Path path = target; path != null && path.startsWith(root); path = path.getParent())
            if (Files.isSymbolicLink(path)) throw new IOException("preset.conflict");
    }
    private static Map<String,Path> modIds(Path directory) throws IOException {
        Map<String,Path> result = new HashMap<>();
        if (!Files.isDirectory(directory)) return result;
        try (var files = Files.list(directory)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith(".jar")).toList()) {
                if (Files.isSymbolicLink(file) || !Files.isRegularFile(file)) throw new IOException("preset.conflict");
                try (ZipFile zip = new ZipFile(file.toFile())) {
                    var entry = zip.getEntry("fabric.mod.json"); if (entry == null) continue;
                    try (var reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                        String id = JsonParser.parseReader(reader).getAsJsonObject().get("id").getAsString();
                        if (result.putIfAbsent(id, file) != null) throw new IOException("preset.conflict");
                    }
                } catch (java.util.zip.ZipException invalidJar) { throw new IOException("preset.conflict"); }
            }
        }
        return result;
    }
    private static String hash(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-512"); byte[] buffer = new byte[65536]; int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException failure) { throw new IOException("preset.failed"); }
    }
    private static String hash(byte[] bytes) throws IOException {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(bytes)); }
        catch (NoSuchAlgorithmException failure) { throw new IOException("preset.failed"); }
    }
}
