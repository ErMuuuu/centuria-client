package dev.freebuff.launcher.config;

import dev.freebuff.launcher.util.Os;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Filesystem layout for Centuria Launcher. Everything lives under one root so
 * the launcher never touches a shared .minecraft directory:
 *
 * <pre>
 * &lt;root&gt;/
 *   accounts.json               offline accounts + active name
 *   settings.json               launcher settings (RAM, language, theme)
 *   profiles.json               legacy profile registry (transitional)
 *   modpacks.json               modpack registry
 *   modpacks/&lt;name&gt;/mods/      per-modpack mods directory
 *   versions/&lt;mc&gt;/&lt;mc&gt;.jar     vanilla jars (shared across modpacks)
 *   versions/&lt;mc&gt;/&lt;mc&gt;.json
 *   libraries/                  resolved Mojang + Fabric libraries
 *   assets/                     shared game assets + indexes
 *   natives/&lt;mc&gt;/              extracted LWJGL natives
 *   logs/launcher.log
 * </pre>
 */
public final class LauncherPaths {

    private final Path root;

    public LauncherPaths() {
        this(defaultRoot());
    }

    public LauncherPaths(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    /**
     * Default root: {@code %APPDATA%/.centuria} on Windows,
     * {@code ~/Library/Application Support/centuria} on macOS, {@code ~/.centuria}
     * elsewhere.
     */
    public static Path defaultRoot() {
        String explicit=System.getProperty("centuria.dataRoot");
        if(explicit==null||explicit.isBlank())explicit=System.getenv("CENTURIA_DATA_ROOT");
        if(explicit!=null&&!explicit.isBlank())return Path.of(explicit).toAbsolutePath().normalize();
        Os os=Os.current();Path home=Paths.get(System.getProperty("user.home"));
        if(os==Os.WINDOWS){String appData=System.getenv("APPDATA");return existingRoot(appData==null?home:Paths.get(appData),".centuria",false);}
        if(os==Os.MACOS)return existingRoot(home.resolve("Library/Application Support"),"centuria",false);
        return existingRoot(home,".centuria",true);
    }

    /** Reuse an existing installation's path, preserving its path-scoped keyring identity and all files. */
    static Path existingRoot(Path base,String name,boolean hiddenOnly) {
        Path preferred=base.resolve(name);
        if(Files.exists(preferred,java.nio.file.LinkOption.NOFOLLOW_LINKS))return preferred;
        Path existing=null;int count=0;
        try(var directories=Files.newDirectoryStream(base)){
            for(Path candidate:directories){
                if(++count>512)break;
                if(hiddenOnly&&!candidate.getFileName().toString().startsWith("."))continue;
                if(Files.isSymbolicLink(candidate)||!Files.isDirectory(candidate,java.nio.file.LinkOption.NOFOLLOW_LINKS))continue;
                if(!Files.isRegularFile(candidate.resolve("modpacks.json"),java.nio.file.LinkOption.NOFOLLOW_LINKS)
                   ||!Files.isDirectory(candidate.resolve("modpacks"),java.nio.file.LinkOption.NOFOLLOW_LINKS)
                   ||!Files.isRegularFile(candidate.resolve("settings.json"),java.nio.file.LinkOption.NOFOLLOW_LINKS))continue;
                if(existing!=null)return preferred;
                existing=candidate;
            }
        }catch(java.io.IOException ignored){/* A fresh installation uses the Centuria root. */}
        return existing==null?preferred:existing;
    }

    public Path root() {
        return this.root;
    }

    // ------------------------------------------------------------------
    // Launcher-owned files
    // ------------------------------------------------------------------

    /** Offline account list + active username. */
    public Path accountsFile() {
        return this.root.resolve("accounts.json");
    }

    /** Launcher settings (RAM, language, theme). */
    public Path settingsFile() {
        return this.root.resolve("settings.json");
    }

    // ------------------------------------------------------------------
    // Legacy profiles (transitional — kept so old data is not lost)
    // ------------------------------------------------------------------

    public Path profilesRegistryFile() {
        return this.root.resolve("profiles.json");
    }

    public Path profilesDir() {
        return this.root.resolve("profiles");
    }

    public Path profileDir(String profileId) {
        return this.profilesDir().resolve(profileId);
    }

    public Path profileModsDir(String profileId) {
        return this.profileDir(profileId).resolve("mods");
    }

    // ------------------------------------------------------------------
    // Modpacks
    // ------------------------------------------------------------------

    public Path modpacksRegistryFile() {
        return this.root.resolve("modpacks.json");
    }

    public Path modpacksDir() {
        return this.root.resolve("modpacks");
    }

    public Path modpackDir(String modpackName) {
        return this.modpacksDir().resolve(sanitize(modpackName));
    }

    public Path modpackModsDir(String modpackName) {
        return this.modpackDir(modpackName).resolve("mods");
    }

    /**
     * @return a filesystem-safe directory name for a modpack (letters,
     *         digits, space, dash, underscore; max 48 chars).
     */
    public static String sanitize(String name) {
        String cleaned = name == null ? "" : name.replaceAll("[^A-Za-z0-9\\-_ ]", "").trim();
        if (cleaned.isEmpty()) {
            cleaned = "modpack";
        }
        return cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
    }

    // ------------------------------------------------------------------
    // Shared game files (across all profiles and modpacks)
    // ------------------------------------------------------------------

    public Path versionsDir() {
        return this.root.resolve("versions");
    }

    /** Version identifiers must remain one portable path segment, including historical display names. */
    private static String versionSegment(String value) {
        if(value==null||value.isBlank()||value.length()>160||value.equals(".")||value.equals("..")
                ||value.endsWith(".")||value.endsWith(" ")||value.chars().anyMatch(c->c<32||c==127||"/\\:<>\"|?*".indexOf(c)>=0))
            throw new IllegalArgumentException("Invalid Minecraft version identifier");
        String stem=value.split("\\.",2)[0].toUpperCase(java.util.Locale.ROOT);
        if(stem.matches("CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]"))throw new IllegalArgumentException("Invalid Minecraft version identifier");
        return value;
    }

    public Path versionDir(String mcVersion) {
        return this.versionsDir().resolve(versionSegment(mcVersion));
    }

    public Path versionJar(String mcVersion) {
        return this.versionDir(mcVersion).resolve(mcVersion + ".jar");
    }

    public Path versionJson(String mcVersion) {
        return this.versionDir(mcVersion).resolve(mcVersion + ".json");
    }

    public Path librariesDir() {
        return this.root.resolve("libraries");
    }

    public Path assetsDir() {
        return this.root.resolve("assets");
    }

    public Path assetIndexesDir() {
        return this.assetsDir().resolve("indexes");
    }

    public Path assetObjectsDir() {
        return this.assetsDir().resolve("objects");
    }

    public Path nativesDir(String mcVersion) {
        return this.root.resolve("natives").resolve(versionSegment(mcVersion));
    }

    public Path logsDir() {
        return this.root.resolve("logs");
    }

    // ------------------------------------------------------------------
    // Managed Java runtimes (downloaded automatically per pack)
    // ------------------------------------------------------------------

    /** Managed JRE for a Java major version (e.g. {@code java/21}). */
    public Path javaDir(int major) {
        return this.root.resolve("java").resolve(String.valueOf(major));
    }

    /** Download/extract scratch space for runtime installs. */
    public Path javaDownloadsDir() {
        return this.root.resolve("java").resolve("downloads");
    }

    /** Creates the whole directory skeleton on first run. */
    public void createDefaults() throws IOException {
        Files.createDirectories(this.profilesDir());
        Files.createDirectories(this.modpacksDir());
        Files.createDirectories(this.versionsDir());
        Files.createDirectories(this.librariesDir());
        Files.createDirectories(this.assetIndexesDir());
        Files.createDirectories(this.assetObjectsDir());
        Files.createDirectories(this.logsDir());
    }
}
