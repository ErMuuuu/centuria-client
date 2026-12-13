package dev.freebuff.launcher.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Builds and activates the per-account skin resource pack applied on every
 * launch.
 *
 * <p>Offline accounts have no Mojang session, so the game can never know
 * about a skin the launcher holds locally — vanilla falls back to Steve/Alex
 * and the customized look never appears in-game. The fix is a tiny generated
 * resource pack that replaces the <b>default player skin</b> texture, plus
 * activation through {@code options.txt}.</p>
 *
 * <p>Three details that make this actually work across versions:</p>
 * <ol>
 *   <li><b>Texture paths:</b> since 1.19.3 the default player skins live at
 *       {@code textures/entity/player/wide/steve.png} and
 *       {@code .../slim/alex.png} (before that: {@code textures/entity/steve.png}
 *       / {@code alex.png}). The pack ships all four entries.</li>
 *   <li><b>Steve vs Alex:</b> the game picks the default skin
 *       (wide/slim) deterministically from the player's UUID, so both are
 *       patched — otherwise UUIDs hashing to Alex would still show vanilla.</li>
 *   <li><b>pack_format:</b> a wrong format makes the game mark the pack
 *       incompatible and skip auto-activation. The format is derived from the
 *       Minecraft version, with a wide {@code supported_formats} range for
 *       future releases.</li>
 * </ol>
 *
 * <p>Activation writes the {@code resourcePacks} key of the game
 * directory's {@code options.txt} (modern versions) / {@code resourcePack}
 * (pre-1.13). Vanilla has no command-line flag for resource packs — a
 * {@code --resourcePacks} argument is silently ignored, which is why an
 * earlier implementation never showed the skin in-game.</p>
 *
 * <p>The pack is rebuilt only when the source skin bytes change (SHA-1 +
 * pack-format tracked in a sidecar file), cached per username under
 * {@code <root>/skins/<name>/}.</p>
 */
public final class SkinPatcher {

    private static final Logger LOG = LoggerFactory.getLogger(SkinPatcher.class);

    private static final String PACK_MCMETA = "pack.mcmeta";

    /**
     * Every location the game reads the default player skin from, across
     * versions. All get the same patched texture; each game version simply
     * loads the one it knows.
     */
    private static final String[] PLAYER_TEXTURES = {
            "assets/minecraft/textures/entity/steve.png",             // 1.8 – 1.19.2 (wide)
            "assets/minecraft/textures/entity/alex.png",              // 1.8 – 1.19.2 (slim)
            "assets/minecraft/textures/entity/player/wide/steve.png", // 1.19.3+ (wide)
            "assets/minecraft/textures/entity/player/slim/alex.png"   // 1.19.3+ (slim)
    };

    /**
     * Ensures the skin pack for {@code username} exists, matches
     * {@code skinSource} and {@code mcVersion}; @return the pack zip path
     * (empty string when there is no custom skin to apply).
     */
    public synchronized String ensureSkinPack(String username, String skinSource,
                                              Path clientJar, String mcVersion)
            throws IOException {
        if (skinSource == null || skinSource.isBlank()) {
            return ""; // default Steve/Alex — nothing to apply
        }
        byte[] skinBytes = readSkinBytes(skinSource.trim());
        if (skinBytes.length == 0) {
            LOG.info("Skin source unreadable, skipping pack: {}", skinSource);
            return "";
        }
        String hash = sha1(skinBytes) + "/" + packFormatFor(mcVersion);
        Path packDir = packDirFor(username, clientJar);
        Files.createDirectories(packDir);
        Path packJar = packDir.resolve("centuria-skin-" + sanitize(username) + ".zip");

        Path stamp = packDir.resolve("source.sha1");
        if (Files.isRegularFile(packJar) && Files.isRegularFile(stamp)
                && hash.equals(Files.readString(stamp).trim())) {
            return packJar.toAbsolutePath().toString(); // unchanged: reuse
        }

        byte[] vanillaDefault = extractVanillaDefault(clientJar);
        byte[] patched = composite(skinBytes, vanillaDefault);
        writePack(packJar, patched, mcVersion);
        Files.writeString(stamp, hash + "\n", StandardCharsets.UTF_8);
        LOG.info("Skin pack rebuilt for {} from {} ({})", username, skinSource, mcVersion);
        return packJar.toAbsolutePath().toString();
    }

    // ------------------------------------------------------------------
    // options.txt activation (the part that actually turns the pack on)
    // ------------------------------------------------------------------

    /**
     * Marks the skin pack as selected in the game directory's options file.
     * Modern versions (1.13+) store a JSON list under {@code resourcePacks}
     * where file packs from {@code <gameDir>/resourcepacks/} use the
     * {@code file/<name>} id; pre-1.13 stores a single name under
     * {@code resourcePack}. The skin pack is placed first (highest
     * priority); any other user packs stay selected below it.
     */
    public static void activateSkinPack(Path gameDir, String zipName, String mcVersion)
            throws IOException {
        Path options = gameDir.resolve("options.txt");
        LinkedHashMap<String, String> entries = readOptions(options);
        if (isLegacyPackaging(mcVersion)) {
            entries.put("resourcePack", zipName);
            entries.computeIfPresent("resourcePacks", (k, v) -> withoutSkinPacks(gameDir,v));
        } else {
            entries.put("resourcePacks", withSkinPackFirst(gameDir,entries.get("resourcePacks"), zipName));
        }
        writeOptions(options, entries);
    }

    /**
     * Removes the launcher's skin pack from the selection (used when the
     * active account has no custom skin, so a previously applied one does
     * not linger).
     */
    public static void deactivateSkinPack(Path gameDir) throws IOException {
        Path options = gameDir.resolve("options.txt");
        if (!Files.isRegularFile(options)) {
            return;
        }
        LinkedHashMap<String, String> entries = readOptions(options);
        entries.computeIfPresent("resourcePacks", (k, v) -> withoutSkinPacks(gameDir,v));
        entries.computeIfPresent("resourcePack",
                (k, v) -> v != null && isClientSkinPack(gameDir,v) ? "" : v);
        writeOptions(options, entries);
    }

    /** Older generated packs are identified by their manifest, not a former filename prefix. */
    private static boolean isClientSkinPack(Path gameDir,String id) {
        String name=id.startsWith("file/")?id.substring(5):id;
        if(name.startsWith("centuria-skin-"))return true;
        if(!name.endsWith(".zip")||name.contains("/")||name.contains("\\")||name.contains(":"))return false;
        for(String folder:List.of("resourcepacks","texturepacks")){
            Path path=gameDir.resolve(folder).resolve(name);
            if(!Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS))continue;
            try(ZipFile zip=new ZipFile(path.toFile())){
                ZipEntry entry=zip.getEntry(PACK_MCMETA);if(entry==null||entry.getSize()>4096||zip.getEntry(PLAYER_TEXTURES[0])==null)continue;
                try(InputStream in=zip.getInputStream(entry)){
                    byte[] bytes=in.readNBytes(4097);if(bytes.length>4096)continue;
                    var meta=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("pack");
                    if(meta!=null&&meta.has("description")&&"Centuria Client skin".equals(meta.get("description").getAsString()))return true;
                }
            }catch(Exception ignored){/* Unrelated packs remain selected. */}
        }
        return false;
    }

    /** Parses the {@code resourcePacks} JSON list and returns it with the skin pack first. */
    private static String withSkinPackFirst(Path gameDir,String raw, String zipName) {
        List<String> ids = new ArrayList<>();
        if (raw != null && !raw.isBlank()) {
            try {
                for (JsonElement element : JsonParser.parseString(raw).getAsJsonArray()) {
                    ids.add(element.getAsString());
                }
            } catch (Exception ignored) {
                // Corrupt line: start over rather than crash the launch.
            }
        }
        String ours = "file/" + zipName;
        ids.removeIf(id -> id.equals(ours) || isClientSkinPack(gameDir,id));
        ids.remove("vanilla");
        StringBuilder json = new StringBuilder("[\"vanilla\",\"").append(ours).append('"');
        for (String id : ids) {
            json.append(",\"").append(id).append('"');
        }
        return json.append(']').toString();
    }

    /** @return the list without our skin-pack ids; null when nothing remains. */
    private static String withoutSkinPacks(Path gameDir,String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        List<String> ids = new ArrayList<>();
        try {
            for (JsonElement element : JsonParser.parseString(raw).getAsJsonArray()) {
                String id = element.getAsString();
                if (!isClientSkinPack(gameDir,id)) {
                    ids.add(id);
                }
            }
        } catch (Exception ignored) {
            return null;
        }
        if (ids.isEmpty() || (ids.size() == 1 && "vanilla".equals(ids.get(0)))) {
            return null;
        }
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append('"').append(ids.get(i)).append('"');
        }
        return json.append(']').toString();
    }

    /** Reads {@code key:value} lines preserving order. */
    private static LinkedHashMap<String, String> readOptions(Path file) throws IOException {
        LinkedHashMap<String, String> entries = new LinkedHashMap<>();
        if (Files.isRegularFile(file)) {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                int split = line.indexOf(':');
                if (split > 0) {
                    entries.put(line.substring(0, split), line.substring(split + 1));
                }
            }
        }
        return entries;
    }

    private static void writeOptions(Path file, LinkedHashMap<String, String> entries)
            throws IOException {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            out.append(entry.getKey()).append(':').append(entry.getValue()).append('\n');
        }
        Files.createDirectories(file.getParent());
        Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------
    // Texture work
    // ------------------------------------------------------------------

    /**
     * Pulls the vanilla default player texture out of the client jar as the
     * composite base (keeps vanilla content wherever the custom skin is
     * transparent). Falls back to a blank canvas when unreadable — the
     * composite paints every opaque skin pixel explicitly either way.
     */
    private byte[] extractVanillaDefault(Path clientJar) {
        if (clientJar != null && Files.isRegularFile(clientJar)) {
            try (ZipFile zip = new ZipFile(clientJar.toFile())) {
                for (String entryName : PLAYER_TEXTURES) {
                    ZipEntry entry = zip.getEntry(entryName);
                    if (entry != null) {
                        try (InputStream in = zip.getInputStream(entry)) {
                            return in.readAllBytes();
                        }
                    }
                }
            } catch (Exception e) {
                LOG.info("Default player texture extraction failed: {}", e.toString());
            }
        }
        return new byte[0];
    }

    /**
     * Composites the custom skin over the vanilla Steve texture. The base
     * keeps every pixel the skin leaves transparent (e.g. armour trim on a
     * sleeve stays vanilla); the skin's opaque pixels overwrite Steve's.
     */
    private static byte[] composite(byte[] skinPng, byte[] basePng) throws IOException {
        BufferedImage skin = ImageIO.read(new java.io.ByteArrayInputStream(skinPng));
        if (skin == null) {
            throw new IOException("Skin is not a decodable PNG");
        }
        skin = expandLegacy(skin);

        BufferedImage base = basePng.length > 0
                ? ImageIO.read(new java.io.ByteArrayInputStream(basePng))
                : null;

        int width = Math.max(64, skin.getWidth());
        int height = Math.max(64, skin.getHeight());
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = new int[width * height];
        if (base != null && base.getWidth() == width && base.getHeight() == height) {
            base.getRGB(0, 0, width, height, pixels, 0, width);
        }

        int[] skinPixels = new int[skin.getWidth() * skin.getHeight()];
        skin.getRGB(0, 0, skin.getWidth(), skin.getHeight(), skinPixels, 0, skin.getWidth());
        for (int y = 0; y < skin.getHeight(); y++) {
            for (int x = 0; x < skin.getWidth(); x++) {
                int argb = skinPixels[y * skin.getWidth() + x];
                if ((argb >>> 24) != 0) {
                    pixels[y * width + x] = argb;
                }
            }
        }
        out.setRGB(0, 0, width, height, pixels, 0, width);

        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
        if (!ImageIO.write(out, "png", buffer)) {
            throw new IOException("PNG encoding of the patched skin failed");
        }
        return buffer.toByteArray();
    }

    /**
     * Converts legacy 64x32 skins to the modern 64x64 layout: the top half
     * is kept as-is and the left limbs are generated by horizontally
     * mirroring the right limbs (the same convention Mojang's own skin
     * converter uses on upload).
     */
    private static BufferedImage expandLegacy(BufferedImage skin) {
        if (skin.getHeight() >= 64) {
            return skin;
        }
        BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.drawImage(skin, 0, 0, null);
        g.dispose();
        mirrorRegion(out, 0, 16, 16, 48);  // right leg base → left leg base
        mirrorRegion(out, 40, 16, 32, 48); // right arm base → left arm base
        mirrorRegion(out, 0, 32, 0, 48);   // right leg overlay → left leg overlay
        mirrorRegion(out, 40, 32, 48, 48); // right arm overlay → left arm overlay
        return out;
    }

    /** Copies the 16x16 region at (sx,sy) horizontally flipped into (dx,dy). */
    private static void mirrorRegion(BufferedImage img, int sx, int sy, int dx, int dy) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                img.setRGB(dx + x, dy + y, img.getRGB(sx + 15 - x, sy + y));
            }
        }
    }

    /** Writes a resource pack with fixed entry timestamps (byte-stable output). */
    private static void writePack(Path target, byte[] patchedPng, String mcVersion)
            throws IOException {
        // pack.mcmeta must be the FIRST entry for the game to accept the file.
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put(PACK_MCMETA, packMcmetaJson(mcVersion).getBytes(StandardCharsets.UTF_8));
        for (String texture : PLAYER_TEXTURES) {
            entries.put(texture, patchedPng);
        }

        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temp))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                ZipEntry zipEntry = new ZipEntry(entry.getKey());
                zipEntry.setTime(0L); // identical inputs → identical zips
                zip.putNextEntry(zipEntry);
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static String packMcmetaJson(String mcVersion) {
        int format = packFormatFor(mcVersion);
        // supported_formats keeps the pack compatible with future releases;
        // versions that predate the field simply ignore it.
        return "{\"pack\":{\"pack_format\":" + format
                + ",\"supported_formats\":[1,999],"
                + "\"description\":\"Centuria Client skin\"}}";
    }

    /**
     * Resource-pack format for the given release version (format history per
     * minecraft.wiki). Unknown/snapshot versions fall back to the newest
     * known value — the wide {@code supported_formats} range covers them.
     */
    static int packFormatFor(String mcVersion) {
        int[] v = parseVersion(mcVersion);
        if (v == null) {
            return 64;
        }
        int minor = v[1];
        int patch = v[2];
        if (minor <= 8) return 1;
        if (minor <= 10) return 2;
        if (minor <= 12) return 3;
        if (minor <= 14) return 4;
        if (minor == 15 || (minor == 16 && patch <= 1)) return 5;
        if (minor == 16) return 6;
        if (minor == 17) return 7;
        if (minor == 18) return 8;
        if (minor == 19 && patch <= 2) return 9;
        if (minor == 19 && patch == 3) return 12;
        if (minor == 19) return 13;
        if (minor == 20 && patch <= 1) return 15;
        if (minor == 20 && patch == 2) return 18;
        if (minor == 20 && patch <= 4) return 22;
        if (minor == 20) return 32;
        if (minor == 21 && patch <= 1) return 34;
        if (minor == 21 && patch <= 3) return 42;
        if (minor == 21 && patch == 4) return 46;
        if (minor == 21 && patch == 5) return 55;
        if (minor == 21 && patch == 6) return 63;
        return 64;
    }

    /** true when the version predates the multi-pack options format (1.13). */
    private static boolean isLegacyPackaging(String mcVersion) {
        int[] v = parseVersion(mcVersion);
        return v != null && v[1] < 13;
    }

    /** @return {major, minor, patch} for "1.x.y" strings, or null when unparseable. */
    private static int[] parseVersion(String mcVersion) {
        if (mcVersion == null) {
            return null;
        }
        try {
            String[] parts = mcVersion.trim().split("[.\\-]");
            if (parts.length < 2 || !"1".equals(parts[0])) {
                return null;
            }
            int minor = Integer.parseInt(parts[1]);
            int patch = parts.length >= 3 ? Integer.parseInt(parts[2]) : 0;
            return new int[]{1, minor, patch};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** Per-account cache dir: {@code <root>/skins/<sanitized name>/}. */
    private static Path packDirFor(String username, Path clientJar) {
        // clientJar = <root>/versions/<mc>/<mc>.jar → root is three levels up.
        Path mcDir = clientJar == null ? null : clientJar.getParent();
        Path versions = mcDir == null ? null : mcDir.getParent();
        Path root = versions == null ? null : versions.getParent();
        return root == null
                ? Path.of(System.getProperty("java.io.tmpdir"), "centuria-skins", sanitize(username))
                : root.resolve("skins").resolve(sanitize(username));
    }

    /** Reads the skin from disk or https; empty array when unreadable. */
    private static byte[] readSkinBytes(String source) {
        try {
            if (source.contains("://")) {
                return dev.freebuff.launcher.util.Http.getBytes(source);
            }
            Path file = Path.of(source);
            return Files.isRegularFile(file) ? Files.readAllBytes(file) : new byte[0];
        } catch (Exception e) {
            LOG.info("Skin source unreadable ({}): {}", source, e.toString());
            return new byte[0];
        }
    }

    private static String sha1(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(digest.digest(data));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM is missing SHA-1", e);
        }
    }

    /** Same charset as LauncherPaths.sanitize. */
    private static String sanitize(String name) {
        String cleaned = name == null ? "" : name.replaceAll("[^A-Za-z0-9\\-_ ]", "").trim();
        return cleaned.isEmpty() ? "player" : cleaned;
    }
}
