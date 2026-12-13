package dev.freebuff.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;
import dev.freebuff.launcher.util.Os;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Resolves the <b>right</b> Java runtime for a modpack and, when none is
 * installed, downloads one automatically — the behaviour Modrinth's app has.
 *
 * <p>Minecraft's own metadata declares the required major version
 * ({@code javaVersion.majorVersion}); legacy version JSONs omit it, so a
 * version table fills the gap (1.20.5+ → 21, 1.18–1.20.4 → 17, 1.17 → 17,
 * 1.16.5 and older → 8). The launcher then tries, in order:</p>
 *
 * <ol>
 *   <li>a runtime it already manages under {@code <root>/java/<major>}</li>
 *   <li>the JVM the launcher itself runs on (the jpackage runtime)</li>
 *   <li>{@code JAVA_HOME} and every installed JDK/JRE directory</li>
 *   <li>a Temurin JRE download from Adoptium, extracted into the managed
 *       directory and verified by SHA-256</li>
 * </ol>
 *
 * <p>Without this, a 1.8.9 pack ran on Java 21 and Fabric died with an
 * unhelpful mixin/class-file error instead of a clear message.</p>
 */
public final class JavaRuntimes {

    /** Adoptium (Eclipse Temurin) assets API — what Modrinth also ships. */
    private static final String ADOPTIUM_API = "https://api.adoptium.net/v3/assets/latest/";

    private final LauncherPaths paths;
    /** major version → resolved java executable (per session). */
    private final Map<Integer, String> resolved = new HashMap<>();

    public JavaRuntimes(LauncherPaths paths) {
        this.paths = paths;
    }

    /**
     * @param versionJson Mojang's version JSON for the pack (may be null)
     * @param mcVersion   Minecraft version id (fallback table)
     * @return the Java major version this pack must run on
     */
    public int requiredMajor(JsonObject versionJson, String mcVersion) {
        if (versionJson != null && versionJson.has("javaVersion")
                && versionJson.get("javaVersion").isJsonObject()) {
            JsonObject declared = versionJson.getAsJsonObject("javaVersion");
            if (declared.has("majorVersion") && declared.get("majorVersion").isJsonPrimitive()) {
                return declared.get("majorVersion").getAsInt();
            }
        }
        return fallbackMajor(mcVersion);
    }

    /**
     * Ensures a matching JVM exists and returns the {@code java} executable.
     * Blocks; call from a worker thread.
     *
     * @throws IOException with a user-facing explanation when no runtime is
     *         available and the automatic download failed
     */
    public synchronized String ensure(int major, Consumer<String> progress)
            throws IOException, InterruptedException {
        return ensure(major,progress,(done,total)->{});
    }
    public synchronized String ensure(int major, Consumer<String> progress,java.util.function.BiConsumer<Long,Long> bytes)
            throws IOException, InterruptedException {
        String cached = this.resolved.get(major);
        if (cached != null && Files.isRegularFile(Path.of(cached))) {
            return cached;
        }

        Path managed = this.paths.javaDir(major);
        if (majorOf(managed) == major) {
            return remember(major, managed);
        }

        for (Path home : candidates()) {
            if (majorOf(home) == major) {
                progress.accept("Using Java " + major + " (" + home + ")");
                return remember(major, home);
            }
        }

        progress.accept("Java " + major + " is required — downloading a runtime");
        Path downloaded;
        try {
            downloaded = download(major, progress,bytes);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        } catch (IOException e) {
            throw new IOException("This modpack needs Java " + major
                    + ", but no matching runtime was found or could be downloaded ("
                    + e.getMessage() + "). Install Java " + major
                    + " from https://adoptium.net/temurin/releases/?version=" + major
                    + " and launch again.", e);
        }
        return remember(major, downloaded);
    }

    // ------------------------------------------------------------------
    // Discovery
    // ------------------------------------------------------------------

    /** Every JDK/JRE home worth probing, most likely first. */
    private List<Path> candidates() {
        Set<Path> homes = new LinkedHashSet<>();

        String current = System.getProperty("java.home", "");
        if (!current.isBlank()) {
            homes.add(Path.of(current));
        }
        String javaHome = System.getenv("JAVA_HOME");
        if (javaHome != null && !javaHome.isBlank()) {
            homes.add(Path.of(javaHome));
        }
        // Runtimes the launcher downloaded earlier for other packs.
        Path managedRoot = this.paths.root().resolve("java");
        if (Files.isDirectory(managedRoot)) {
            try (var stream = Files.list(managedRoot)) {
                stream.filter(Files::isDirectory).forEach(homes::add);
            } catch (IOException ignored) {
                // Unreadable root: skip it.
            }
        }
        homes.addAll(installedJavaHomes());
        return new ArrayList<>(homes);
    }

    /** Well-known install roots, including their per-version children. */
    private static List<Path> installedJavaHomes() {
        List<Path> homes = new ArrayList<>();
        List<Path> bases = new ArrayList<>();
        if (Os.current() == Os.WINDOWS) {
            for (String env : new String[]{"ProgramFiles", "ProgramFiles(x86)", "ProgramW6432"}) {
                String base = System.getenv(env);
                if (base == null || base.isBlank()) {
                    continue;
                }
                for (String vendor : new String[]{"Java", "Eclipse Adoptium", "AdoptOpenJDK",
                        "Zulu", "Microsoft", "Amazon Corretto", "BellSoft", "Semeru",
                        "JetBrains"}) {
                    Path directory = Path.of(base, vendor);
                    if (Files.isDirectory(directory)) {
                        bases.add(directory);
                    }
                }
            }
        } else if (Os.current() == Os.MACOS) {
            Path vmRoot = Path.of("/Library/Java/JavaVirtualMachines");
            if (Files.isDirectory(vmRoot)) {
                try (var stream = Files.list(vmRoot)) {
                    stream.filter(Files::isDirectory)
                            .map(path -> path.resolve("Contents").resolve("Home"))
                            .filter(Files::isDirectory)
                            .forEach(homes::add);
                } catch (IOException ignored) {
                    // Skip unreadable root.
                }
            }
            bases.add(Path.of(System.getProperty("user.home"), "Library", "Java",
                    "JavaVirtualMachines"));
        } else {
            bases.add(Path.of("/usr/lib/jvm"));
            bases.add(Path.of("/usr/java"));
            bases.add(Path.of("/opt/java"));
        }

        for (Path base : bases) {
            if (!Files.isDirectory(base)) {
                continue;
            }
            try (var stream = Files.list(base)) {
                stream.filter(Files::isDirectory).forEach(homes::add);
            } catch (IOException ignored) {
                // Skip unreadable vendor directory.
            }
        }
        return homes;
    }

    /**
     * @return the major version of the JVM at {@code home}, or -1 when the
     *         directory holds no runnable java binary
     */
    private static int majorOf(Path home) {
        if (home == null) {
            return -1;
        }
        String executable = Os.current() == Os.WINDOWS ? "java.exe" : "java";
        Path binary = home.resolve("bin").resolve(executable);
        if (!Files.isRegularFile(binary) || !Files.isExecutable(binary)) {
            return -1;
        }
        // A JDK/JRE always ships a `release` file — far cheaper than running
        // the JVM for every candidate directory.
        Path release = home.resolve("release");
        if (Files.isRegularFile(release)) {
            try {
                for (String line : Files.readAllLines(release, StandardCharsets.UTF_8)) {
                    if (line.startsWith("JAVA_VERSION=")) {
                        String value = line.substring("JAVA_VERSION=".length())
                                .replace("\"", "").trim();
                        int major = majorFromVersion(value);
                        if (major > 0) {
                            return major;
                        }
                    }
                }
            } catch (IOException ignored) {
                // Fall through to probing the binary.
            }
        }
        try {
            Process process = new ProcessBuilder(binary.toString(), "-version")
                    .redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor();
            var matcher = java.util.regex.Pattern
                    .compile("version \"([^\"]+)\"").matcher(output);
            if (matcher.find()) {
                return majorFromVersion(matcher.group(1));
            }
        } catch (IOException | InterruptedException ignored) {
            if (ignored instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }
        return -1;
    }

    /** Parses {@code "21.0.5"}, {@code "1.8.0_412"} and friends. */
    static int majorFromVersion(String version) {
        if (version == null || version.isBlank()) {
            return -1;
        }
        String[] parts = version.trim().split("[._\\-+ ]");
        try {
            int first = Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
            if (first == 1 && parts.length > 1) {
                String second = parts[1].replaceAll("[^0-9]", "");
                if (!second.isEmpty()) {
                    return Integer.parseInt(second);
                }
            }
            return first;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Minecraft version → Java major for legacy metadata that omits
     * {@code javaVersion}. 1.17+ runs on 17; 1.16.5 and older (including the
     * Legacy Fabric 1.8.9 target) need 8.
     */
    static int fallbackMajor(String mcVersion) {
        if(mcVersion!=null&&(mcVersion.startsWith("b")||mcVersion.startsWith("a")||mcVersion.startsWith("inf")))return 8;
        int[] parts = numericParts(mcVersion);
        if (parts.length == 0) {
            return 21;
        }
        if (parts[0] > 1) {
            return 21; // hypothetical 2.x line
        }
        int minor = parts.length > 1 ? parts[1] : 0;
        int patch = parts.length > 2 ? parts[2] : 0;
        if (minor >= 21) {
            return 21;
        }
        if (minor == 20) {
            return patch >= 5 ? 21 : 17;
        }
        if (minor >= 17) {
            return 17;
        }
        return 8;
    }

    private static int[] numericParts(String version) {
        if (version == null) {
            return new int[0];
        }
        String cleaned = version.trim().replaceAll("^[^0-9]+", "");
        if (cleaned.isEmpty()) {
            return new int[0];
        }
        String[] tokens = cleaned.split("[^0-9]+");
        int count = 0;
        int[] values = new int[tokens.length];
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            try {
                values[count++] = Integer.parseInt(token);
            } catch (NumberFormatException ignored) {
                // Ignore non-numeric suffixes (pre-releases).
            }
        }
        return java.util.Arrays.copyOf(values, count);
    }

    private String remember(int major, Path home) {
        String executable = home.resolve("bin")
                .resolve(Os.current() == Os.WINDOWS ? "java.exe" : "java")
                .toAbsolutePath().toString();
        this.resolved.put(major, executable);
        return executable;
    }

    // ------------------------------------------------------------------
    // Download + extraction
    // ------------------------------------------------------------------

    private Path download(int major, Consumer<String> progress,java.util.function.BiConsumer<Long,Long> bytes)
            throws IOException, InterruptedException {
        String osName = switch (Os.current()) {
            case WINDOWS -> "windows";
            case MACOS -> "mac";
            case LINUX -> "linux";
            default -> throw new IOException("Unsupported operating system");
        };
        String arch = architecture();
        String url = ADOPTIUM_API + major + "/hotspot?architecture=" + arch
                + "&image_type=jre&os=" + osName + "&vendor=eclipse";

        JsonArray assets = Json.parse(Http.getString(url)).getAsJsonArray();
        if (assets.isEmpty()) {
            throw new IOException("no Temurin JRE " + major + " build for " + osName + "/" + arch);
        }
        JsonObject binary = assets.get(0).getAsJsonObject()
                .getAsJsonObject("binary");
        JsonObject pkg = binary.has("package") ? binary.getAsJsonObject("package") : binary;
        String link = str(pkg, "link");
        String name = str(pkg, "name");
        String checksum = str(pkg, "checksum");
        if (link.isBlank() || name.isBlank()) {
            throw new IOException("Adoptium returned no package for Java " + major);
        }

        Path archive = this.paths.javaDownloadsDir().resolve(name);
        Files.createDirectories(archive.getParent());
        progress.accept("Downloading Java " + major + " runtime (" + name + ")");
        long size=pkg.has("size")?pkg.get("size").getAsLong():0;
        Http.downloadToFile(link, archive, done->bytes.accept(done,size));
        if (!checksum.isBlank() && !checksum.equalsIgnoreCase(sha256(archive))) {
            Files.deleteIfExists(archive);
            throw new IOException("SHA-256 mismatch for " + name);
        }

        Path staging = this.paths.javaDownloadsDir()
                .resolve("extract-" + major + "-" + System.nanoTime());
        try {
            Files.createDirectories(staging);
            progress.accept("Extracting Java " + major + " runtime");
            if (name.endsWith(".zip")) {
                unzip(archive, staging);
            } else if (name.endsWith(".tar.gz")) {
                untar(archive, staging);
            } else {
                throw new IOException("Unsupported runtime archive: " + name);
            }
            String executable = Os.current() == Os.WINDOWS ? "java.exe" : "java";
            Path home = findJavaHome(staging, executable);
            if (home == null) {
                throw new IOException("Downloaded archive has no bin/" + executable);
            }
            Path target = this.paths.javaDir(major);
            deleteRecursively(target);
            Files.createDirectories(target);
            // Copy rather than move: Windows refuses cross-directory moves
            // inside OneDrive-redirected folders (AccessDeniedException),
            // which is exactly where this launcher lives.
            copyTree(home, target);
            if (majorOf(target) != major) {
                throw new IOException("Downloaded runtime is not Java " + major);
            }
            return target;
        } finally {
            deleteRecursively(staging);
            Files.deleteIfExists(archive);
        }
    }

    private static String architecture() {
        String arch = System.getProperty("os.arch", "").toLowerCase();
        if (arch.contains("aarch64") || arch.contains("arm64")) {
            return "aarch64";
        }
        if (arch.contains("arm")) {
            return "arm";
        }
        return arch.contains("64") ? "x64" : "x86";
    }

    /** Recursively copies {@code source} into an existing {@code destination}. */
    private static void copyTree(Path source, Path destination) throws IOException {
        try (var stream = Files.walk(source)) {
            for (Path path : stream.toList()) {
                Path out = destination.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(path, out, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private static Path findJavaHome(Path root, String executable) throws IOException {
        try (var stream = Files.walk(root, 4)) {
            for (Path path : stream.filter(Files::isRegularFile).toList()) {
                if (path.getFileName().toString().equals(executable)
                        && path.getParent() != null
                        && "bin".equals(path.getParent().getFileName().toString())) {
                    return path.getParent().getParent();
                }
            }
        }
        return null;
    }

    private static void unzip(Path archive, Path destination) throws IOException {
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                Path out = destination.resolve(entry.getName()).normalize();
                if (!out.startsWith(destination)) {
                    throw new IOException("Archive entry escapes target: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    /** Linux/macOS archives are tar.gz; system tar preserves exec bits. */
    private static void untar(Path archive, Path destination) throws IOException, InterruptedException {
        Process process = new ProcessBuilder("tar", "-xzf", archive.toString(),
                "-C", destination.toString()).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (process.waitFor() != 0) {
            throw new IOException("tar failed: " + output.trim());
        }
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("JVM is missing SHA-256", e);
        }
    }

    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best effort: a locked file stays for the next attempt.
                }
            });
        } catch (IOException ignored) {
            // Best effort.
        }
    }

    private static String str(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsString() : "";
    }
}
