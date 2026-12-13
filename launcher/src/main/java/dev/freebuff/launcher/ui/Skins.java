package dev.freebuff.launcher.ui;

import javafx.beans.InvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * Async avatar/thumbnail loading for the UI. Every image resolves on a
 * background pool and is published through an {@link ObservableValue} that
 * cells and the header widget can bind; the FX thread never blocks.
 *
 * <ul>
 *   <li>Skin heads: custom skin (local file or URL) cropped to the 8x8
 *       head area, else the Minotar avatar API ({@code minotar.net/helm}),
 *       else a procedurally drawn Steve fallback (offline-safe).</li>
 *   <li>Mod icons: Modrinth icon URLs with a color-block placeholder
 *       derived from the URL hash when an icon is missing or fails.</li>
 * </ul>
 *
 * <p>Results are cached per source+size; failed fetches are evicted so a
 * retry (next card render) can succeed once connectivity returns.</p>
 */
public final class Skins {

    private static final Logger LOG = LoggerFactory.getLogger(Skins.class);

    private static final ExecutorService POOL =
            Executors.newFixedThreadPool(6, runnable -> {
                Thread thread = new Thread(runnable, "centuria-images");
                thread.setDaemon(true);
                return thread;
            });

    private static final Map<String, CompletableFuture<Image>> CACHE = new ConcurrentHashMap<>();

    private Skins() {
    }

    /** @return the shared image-decode pool (for one-off async decodes). */
    static ExecutorService pool() {
        return POOL;
    }

    // ------------------------------------------------------------------
    // Public API
    // ------------------------------------------------------------------

    /** @return an observable head image for this account (Steve until resolved). */
    public static ObservableValue<Image> skinHead(dev.freebuff.launcher.auth.Account account, int size) {
        String skin = account.skinPathOrUrl();
        return skinHead(account.username(), skin == null ? "" : skin, size);
    }

    /**
     * @return an observable head image: the custom skin's head when
     *         {@code skinPathOrUrl} is set, else the player's Minotar head,
     *         else the Steve fallback.
     */
    public static ObservableValue<Image> skinHead(String username, String skinPathOrUrl, int size) {
        Image fallback = steveHead(size);
        if (skinPathOrUrl != null && !skinPathOrUrl.isBlank()) {
            String source = skinPathOrUrl.trim();
            return new PendingImage("head:" + source + ":" + size,
                    () -> {
                        try {
                            return headFromSkin(source, size);
                        } catch (Exception e) {
                            // Checked exceptions must not escape the Supplier;
                            // null resolves to the Steve fallback image.
                            LOG.info("Custom skin head unavailable ({}): {}", source, e.toString());
                            return null;
                        }
                    }, fallback);
        }
        // Offline names are not authenticated Minecraft identities.
        return new StaticImage(fallback);
    }

    /**
     * @return an observable Modrinth project icon with a generated
     *         letter-avatar placeholder when {@code iconUrl} is
     *         empty/unreachable (see {@link #modIcon(String, String, int)}).
     */
    public static ObservableValue<Image> modIcon(String iconUrl, int size) {
        return modIcon(iconUrl, "", size);
    }

    /**
     * @return an observable Modrinth project icon (or a branded
     *         letter-avatar placeholder when {@code iconUrl} is empty or
     *         unreachable).
     *
     *         <p>Two fixes for "mod covers never load": most Modrinth
     *         icons are <b>WebP</b>, which JavaFX cannot decode, so icon
     *         bytes are routed through the wsrv.nl image proxy
     *         (re-encodes to PNG) before JavaFX sees them — with a direct
     *         fetch as fallback for the PNG/JPG subset. And all fetches go
     *         through the launcher's {@link dev.freebuff.launcher.util.Http}
     *         stack (correct UA, redirects) since JavaFX's own URL loader
     *         is commonly rejected by CDNs.</p>
     */
    public static ObservableValue<Image> modIcon(String iconUrl, String title, int size) {
        if (iconUrl == null || iconUrl.isBlank()) {
            return new StaticImage(letterAvatar(title, iconUrl, size));
        }
        return new PendingImage("icon:" + iconUrl + ":" + size,
                () -> {
                    try {
                        byte[] bytes = fetchDecodableIcon(iconUrl, size);
                        Image image = new Image(new java.io.ByteArrayInputStream(bytes));
                        if (image.isError() || image.getWidth() <= 0) {
                            throw new IllegalStateException("icon body was not a decodable image");
                        }
                        return image;
                    } catch (java.io.IOException | InterruptedException e) {
                        if (e instanceof InterruptedException) {
                            Thread.currentThread().interrupt();
                        }
                        LOG.info("Mod icon unavailable ({}): {}", iconUrl, e.toString());
                        return null; // resolves to the letter-avatar fallback
                    }
                }, letterAvatar(title, iconUrl, size));
    }

    /** @return a mod letter-avatar tile (for mods with no bundled artwork). */
    public static Image letterAvatarImage(String title, int size) {
        return letterAvatar(title, "", size);
    }

    /**
     * @return an observable image produced by {@code loader} on the shared
     *         pool, cached under {@code cacheKey}; {@code fallback} shows
     *         immediately and whenever the loader yields null.
     */
    public static ObservableValue<Image> cachedImage(String cacheKey, Supplier<Image> loader,
                                                     Image fallback) {
        return new PendingImage("local:" + cacheKey, loader, fallback);
    }

    /** Rounds an ImageView's corners (CSS cannot clip bitmap content). */
    public static void round(javafx.scene.image.ImageView view, double arc) {
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
        clip.setArcWidth(arc);
        clip.setArcHeight(arc);
        clip.widthProperty().bind(view.fitWidthProperty());
        clip.heightProperty().bind(view.fitHeightProperty());
        view.setClip(clip);
    }

    /**
     * Fetches icon bytes JavaFX can decode: through the wsrv.nl proxy
     * (WebP → PNG re-encode) first, falling back to a direct fetch when
     * the proxy is unreachable.
     */
    private static byte[] fetchDecodableIcon(String iconUrl, int size)
            throws java.io.IOException, InterruptedException {
        try {
            String proxied = "https://wsrv.nl/?url="
                    + java.net.URLEncoder.encode(iconUrl, java.nio.charset.StandardCharsets.UTF_8)
                    + "&w=" + size + "&h=" + size + "&fit=cover&output=png";
            byte[] bytes = dev.freebuff.launcher.util.Http.getBytes(proxied);
            if (bytes.length > 0) {
                return bytes;
            }
        } catch (InterruptedException e) {
            throw e;
        } catch (Exception e) {
            LOG.info("Icon proxy failed ({}), trying direct: {}", iconUrl, e.toString());
        }
        return dev.freebuff.launcher.util.Http.getBytes(iconUrl);
    }

    // ------------------------------------------------------------------
    // Fetch helpers (run on the background pool)
    // ------------------------------------------------------------------

    private static CompletableFuture<Image> fetch(String key, Supplier<Image> loader) {
        return CACHE.computeIfAbsent(key, k -> {
            CompletableFuture<Image> created = CompletableFuture.supplyAsync(loader, POOL);
            created.whenComplete((image, error) -> {
                if (image == null) {
                    // Evict failures so the next render can retry.
                    CACHE.remove(k, created);
                }
            });
            return created;
        });
    }

    private static Image headFromNetwork(String username, int size) throws Exception {
        String safe = username == null ? "" : username.trim();
        String[] mirrors = {
                "https://minotar.net/helm/" + safe + "/" + size + ".png",
                "https://mc-heads.net/avatar/" + safe + "/" + size
        };
        // Fetched through the app's HTTP stack (User-Agent, redirects) and
        // decoded from bytes — JavaFX's URL loader is commonly 403'd.
        for (String url : mirrors) {
            try {
                byte[] bytes = dev.freebuff.launcher.util.Http.getBytes(url);
                Image image = new Image(new java.io.ByteArrayInputStream(bytes));
                if (!image.isError() && image.getWidth() > 0) {
                    return image;
                }
            } catch (Exception ignored) {
                // Try the next mirror.
            }
        }
        throw new IllegalStateException("No avatar service reachable for " + safe);
    }

    private static Image headFromSkin(String source, int size) throws Exception {
        Image skin;
        if (source.contains("://")) {
            byte[] bytes = dev.freebuff.launcher.util.Http.getBytes(source);
            skin = new Image(new java.io.ByteArrayInputStream(bytes));
        } else {
            if (!Files.exists(Path.of(source))) {
                throw new IllegalStateException("Skin file not found: " + source);
            }
            skin = new Image(Path.of(source).toAbsolutePath().toUri().toString(), false);
        }
        if (skin.isError() || skin.getWidth() < 8 || skin.getHeight() < 16) {
            throw new IllegalStateException("Not a readable Minecraft skin: " + source);
        }
        return cropHead(skin, size);
    }

    /** Nearest-neighbor upscale of the 8x8 head area (8,8)-(16,16). */
    public static Image profileHead(byte[] png,int size){
        Image skin=new Image(new java.io.ByteArrayInputStream(png));
        WritableImage head=new WritableImage(size,size);var reader=skin.getPixelReader();
        if(reader==null||skin.getWidth()!=64||skin.getHeight()!=64)return steveHead(size);
        for(int y=0;y<size;y++)for(int x=0;x<size;x++){int sx=x*8/size,sy=y*8/size;int base=reader.getArgb(8+sx,8+sy),top=reader.getArgb(40+sx,8+sy),alpha=top>>>24;int r=(((top>>16)&255)*alpha+((base>>16)&255)*(255-alpha))/255,g=(((top>>8)&255)*alpha+((base>>8)&255)*(255-alpha))/255,b=((top&255)*alpha+(base&255)*(255-alpha))/255;head.getPixelWriter().setArgb(x,y,0xff000000|(r<<16)|(g<<8)|b);}return head;
    }
    private static Image cropHead(Image skin, int size) {
        PixelReader reader = skin.getPixelReader();
        WritableImage head = new WritableImage(size, size);
        PixelWriter writer = head.getPixelWriter();
        double factor = size / 8.0;
        for (int y = 0; y < size; y++) {
            int sy = 8 + (int) (y / factor);
            for (int x = 0; x < size; x++) {
                int sx = 8 + (int) (x / factor);
                writer.setArgb(x, y, reader.getArgb(sx, sy));
            }
        }
        return head;
    }

    // ------------------------------------------------------------------
    // Procedural fallbacks
    // ------------------------------------------------------------------

    /** Classic Steve face, 8x8, row-major 0xRRGGBB. */
    private static final int[] STEVE_FACE = {
            0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12,
            0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12, 0x2B1B12,
            0x3B2A1E, 0x3B2A1E, 0x3B2A1E, 0x3B2A1E, 0x3B2A1E, 0x3B2A1E, 0x3B2A1E, 0x3B2A1E,
            0x2B1B12, 0xC68863, 0xC68863, 0xC68863, 0xC68863, 0xC68863, 0xC68863, 0x2B1B12,
            0xC68863, 0xFFFFFF, 0x523E92, 0xC68863, 0xC68863, 0xFFFFFF, 0x523E92, 0xC68863,
            0xC68863, 0xC68863, 0xC68863, 0x8A5A3C, 0x8A5A3C, 0xC68863, 0xC68863, 0xC68863,
            0xC68863, 0xC68863, 0xB4714C, 0xB4714C, 0xB4714C, 0xB4714C, 0xC68863, 0xC68863,
            0xC68863, 0xC68863, 0xC68863, 0xB4714C, 0xB4714C, 0xC68863, 0xC68863, 0xC68863,
    };

    /** Memoized default skin texture (the 3D preview polls it per frame). */
    private static volatile Image defaultPreviewSkinCache;

    /**
     * @return the shared default 64x64 Steve skin texture (built once).
     */
    public static Image defaultPreviewSkin() {
        Image cached = defaultPreviewSkinCache;
        if (cached != null) {
            return cached;
        }
        synchronized (Skins.class) {
            if (defaultPreviewSkinCache == null) {
                defaultPreviewSkinCache = new Image(Skins.class.getResourceAsStream("/images/skins/centuria-default.png"));
            }
            return defaultPreviewSkinCache;
        }
    }

    /**
     * Builds the default 64x64 Steve skin texture for the 3D preview when
     * no custom skin is set. Every face rect of all six body parts is
     * filled (an earlier version left side/back faces transparent, which
     * showed as holes in the model), and both 64x64 left-limb regions are
     * painted too since the renderer samples them directly.
     */
    private static Image buildDefaultSteveSkin() {
        WritableImage skin = new WritableImage(64, 64);
        PixelWriter w = skin.getPixelWriter();
        java.util.function.BiConsumer<int[], int[]> fill = (rect, rgb) -> {
            for (int y = rect[1]; y < rect[1] + rect[3]; y++) {
                for (int x = rect[0]; x < rect[0] + rect[2]; x++) {
                    w.setArgb(x, y, 0xFF000000 | rgb[0]);
                }
            }
        };
        int[] hair = {0x2B1B12};
        int[] skinTone = {0xC68863};
        int[] shirt = {0x00A8A8};
        int[] pants = {0x3F3F8F};
        int[] shoes = {0x4C4C4C};

        // --- head (box origin 8,0; faces at y=8) -------------------------
        fill.accept(new int[]{8, 0, 8, 8}, hair);        // top
        fill.accept(new int[]{16, 0, 8, 8}, skinTone);   // bottom
        fill.accept(new int[]{0, 8, 8, 8}, hair);        // right
        fill.accept(new int[]{16, 8, 8, 8}, hair);       // left
        fill.accept(new int[]{24, 8, 8, 8}, hair);       // back

        // --- body (box origin 20,16) -------------------------------------
        fill.accept(new int[]{20, 16, 8, 4}, shirt);     // top
        fill.accept(new int[]{28, 16, 8, 4}, shirt);     // bottom
        fill.accept(new int[]{16, 20, 4, 12}, shirt);    // right
        fill.accept(new int[]{20, 20, 8, 12}, shirt);    // front
        fill.accept(new int[]{28, 20, 4, 12}, shirt);    // left
        fill.accept(new int[]{32, 20, 8, 12}, shirt);    // back

        // --- limbs: sleeves to the elbow, skin below; pant legs with shoes
        int[][] armBoxes = {{40, 16}, {32, 48}};   // right arm, left arm (64x64)
        for (int[] box : armBoxes) {
            int u = box[0];
            int v = box[1];
            fill.accept(new int[]{u + 4, v, 4, 4}, shirt);      // top
            fill.accept(new int[]{u + 8, v, 4, 4}, skinTone);   // bottom (hand)
            for (int[] side : new int[][]{{u, v + 4}, {u + 4, v + 4},
                    {u + 8, v + 4}, {u + 12, v + 4}}) {
                fill.accept(new int[]{side[0], side[1], 4, 5}, shirt);
                fill.accept(new int[]{side[0], side[1] + 5, 4, 7}, skinTone);
            }
        }
        int[][] legBoxes = {{0, 16}, {16, 48}};    // right leg, left leg (64x64)
        for (int[] box : legBoxes) {
            int u = box[0];
            int v = box[1];
            fill.accept(new int[]{u + 4, v, 4, 4}, pants);      // top
            fill.accept(new int[]{u + 8, v, 4, 4}, shoes);      // bottom
            for (int[] side : new int[][]{{u, v + 4}, {u + 4, v + 4},
                    {u + 8, v + 4}, {u + 12, v + 4}}) {
                fill.accept(new int[]{side[0], side[1], 4, 9}, pants);
                fill.accept(new int[]{side[0], side[1] + 9, 4, 3}, shoes);
            }
        }

        // --- real Steve face pixels into the head front (8x8 at 8,8) -----
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                w.setArgb(8 + x, 8 + y, 0xFF000000 | STEVE_FACE[y * 8 + x]);
            }
        }
        return skin;
    }

    /** @return an immediately-available Steve head of exactly {@code size}px. */
    public static Image steveHead(int size) {
        return cropHead(defaultPreviewSkin(), size);
    }

    /**
     * Branded placeholder: a saturated tile in a hue derived from the mod
     * title, with the title's first letter drawn centered — clearly "this
     * mod has no icon" instead of an anonymous color block.
     *
     * <p>The glyph comes from a tiny built-in 5x7 pixel font rather than
     * text rendering: snapshotting a detached {@code Text} node produced
     * blank tiles (it needs a live scene), and a bitmap is deterministic,
     * crisp at any size and thread-safe.</p>
     */
    private static Image letterAvatar(String title, String seed, int size) {
        String letter = title == null || title.isBlank()
                ? "" : title.trim().substring(0, 1).toUpperCase();
        double hue = Math.abs((title == null ? "" : title + seed).hashCode()) % 360.0;

        WritableImage image = new WritableImage(size, size);
        PixelWriter writer = image.getPixelWriter();
        for (int y = 0; y < size; y++) {
            // Gentle vertical shade keeps the tile from looking flat.
            double shade = 0.46 - 0.16 * (y / (double) Math.max(1, size - 1));
            int rgb = toRgb(Color.hsb(hue, 0.40, shade));
            for (int x = 0; x < size; x++) {
                writer.setArgb(x, y, 0xFF000000 | rgb);
            }
        }

        String[] glyph = GLYPHS.get(letter.isEmpty() ? "?" : letter);
        if (glyph == null) {
            return image;
        }
        int rows = glyph.length;
        int cols = glyph[0].length();
        // Letter occupies ~46% of the tile, snapped to whole pixels.
        int pixel = Math.max(1, (int) Math.round(size * 0.46 / rows));
        int x0 = (size - cols * pixel) / 2;
        int y0 = (size - rows * pixel) / 2;
        int white = 0xFFF4F4FA;
        for (int row = 0; row < rows; row++) {
            String line = glyph[row];
            for (int col = 0; col < cols; col++) {
                if (line.charAt(col) != '1') {
                    continue;
                }
                for (int dy = 0; dy < pixel; dy++) {
                    for (int dx = 0; dx < pixel; dx++) {
                        int px = x0 + col * pixel + dx;
                        int py = y0 + row * pixel + dy;
                        if (px >= 0 && py >= 0 && px < size && py < size) {
                            writer.setArgb(px, py, white);
                        }
                    }
                }
            }
        }
        return image;
    }

    private static int toRgb(Color color) {
        int r = (int) Math.round(color.getRed() * 255);
        int g = (int) Math.round(color.getGreen() * 255);
        int b = (int) Math.round(color.getBlue() * 255);
        return (r << 16) | (g << 8) | b;
    }

    /** Minimal 5x7 bitmap font for icon monograms ({@code '1'} = ink). */
    private static final Map<String, String[]> GLYPHS = Map.ofEntries(
            Map.entry("A", new String[]{"01110", "10001", "10001", "11111", "10001", "10001", "10001"}),
            Map.entry("B", new String[]{"11110", "10001", "10001", "11110", "10001", "10001", "11110"}),
            Map.entry("C", new String[]{"01111", "10000", "10000", "10000", "10000", "10000", "01111"}),
            Map.entry("D", new String[]{"11110", "10001", "10001", "10001", "10001", "10001", "11110"}),
            Map.entry("E", new String[]{"11111", "10000", "10000", "11110", "10000", "10000", "11111"}),
            Map.entry("F", new String[]{"11111", "10000", "10000", "11110", "10000", "10000", "10000"}),
            Map.entry("G", new String[]{"01111", "10000", "10000", "10111", "10001", "10001", "01110"}),
            Map.entry("H", new String[]{"10001", "10001", "10001", "11111", "10001", "10001", "10001"}),
            Map.entry("I", new String[]{"11111", "00100", "00100", "00100", "00100", "00100", "11111"}),
            Map.entry("J", new String[]{"00111", "00010", "00010", "00010", "10010", "10010", "01100"}),
            Map.entry("K", new String[]{"10001", "10010", "10100", "11000", "10100", "10010", "10001"}),
            Map.entry("L", new String[]{"10000", "10000", "10000", "10000", "10000", "10000", "11111"}),
            Map.entry("M", new String[]{"10001", "11011", "10101", "10101", "10001", "10001", "10001"}),
            Map.entry("N", new String[]{"10001", "11001", "10101", "10011", "10001", "10001", "10001"}),
            Map.entry("O", new String[]{"01110", "10001", "10001", "10001", "10001", "10001", "01110"}),
            Map.entry("P", new String[]{"11110", "10001", "10001", "11110", "10000", "10000", "10000"}),
            Map.entry("Q", new String[]{"01110", "10001", "10001", "10001", "10101", "10010", "01101"}),
            Map.entry("R", new String[]{"11110", "10001", "10001", "11110", "10100", "10010", "10001"}),
            Map.entry("S", new String[]{"01111", "10000", "10000", "01110", "00001", "00001", "11110"}),
            Map.entry("T", new String[]{"11111", "00100", "00100", "00100", "00100", "00100", "00100"}),
            Map.entry("U", new String[]{"10001", "10001", "10001", "10001", "10001", "10001", "01110"}),
            Map.entry("V", new String[]{"10001", "10001", "10001", "10001", "10001", "01010", "00100"}),
            Map.entry("W", new String[]{"10001", "10001", "10001", "10101", "10101", "11011", "10001"}),
            Map.entry("X", new String[]{"10001", "10001", "01010", "00100", "01010", "10001", "10001"}),
            Map.entry("Y", new String[]{"10001", "10001", "01010", "00100", "00100", "00100", "00100"}),
            Map.entry("Z", new String[]{"11111", "00001", "00010", "00100", "01000", "10000", "11111"}),
            Map.entry("0", new String[]{"01110", "10011", "10101", "10101", "10101", "11001", "01110"}),
            Map.entry("1", new String[]{"00100", "01100", "00100", "00100", "00100", "00100", "01110"}),
            Map.entry("2", new String[]{"01110", "10001", "00001", "00010", "00100", "01000", "11111"}),
            Map.entry("3", new String[]{"11110", "00001", "00001", "01110", "00001", "00001", "11110"}),
            Map.entry("4", new String[]{"00010", "00110", "01010", "10010", "11111", "00010", "00010"}),
            Map.entry("5", new String[]{"11111", "10000", "11110", "00001", "00001", "10001", "01110"}),
            Map.entry("6", new String[]{"00110", "01000", "10000", "11110", "10001", "10001", "01110"}),
            Map.entry("7", new String[]{"11111", "00001", "00010", "00100", "01000", "01000", "01000"}),
            Map.entry("8", new String[]{"01110", "10001", "10001", "01110", "10001", "10001", "01110"}),
            Map.entry("9", new String[]{"01110", "10001", "10001", "01111", "00001", "00010", "01100"}),
            Map.entry("?", new String[]{"01110", "10001", "00001", "00010", "00100", "00000", "00100"}));

    // ------------------------------------------------------------------
    // ObservableValue plumbing
    // ------------------------------------------------------------------

    /** Lazily-fetched image: placeholder now, real pixels when they land. */
    private static final class PendingImage implements ObservableValue<Image> {

        private final javafx.beans.property.ObjectProperty<Image> value =
                new javafx.beans.property.SimpleObjectProperty<>();

        PendingImage(String cacheKey, Supplier<Image> loader, Image fallback) {
            this.value.set(fallback);
            fetch(cacheKey, loader).whenComplete((image, error) ->
                    Platform.runLater(() -> this.value.set(image != null ? image : fallback)));
        }

        @Override
        public void addListener(InvalidationListener listener) {
            this.value.addListener(listener);
        }

        @Override
        public void addListener(ChangeListener<? super Image> listener) {
            this.value.addListener(listener);
        }

        @Override
        public void removeListener(InvalidationListener listener) {
            this.value.removeListener(listener);
        }

        @Override
        public void removeListener(ChangeListener<? super Image> listener) {
            this.value.removeListener(listener);
        }

        @Override
        public Image getValue() {
            return this.value.get();
        }
    }

    /** An already-resolved image wrapped as an ObservableValue. */
    private static final class StaticImage implements ObservableValue<Image> {

        private final Image image;
        private final List<InvalidationListener> invalidation = new ArrayList<>();
        private final List<ChangeListener<? super Image>> changes = new ArrayList<>();

        StaticImage(Image image) {
            this.image = image;
        }

        @Override
        public void addListener(InvalidationListener listener) {
            this.invalidation.add(listener);
        }

        @Override
        public void addListener(ChangeListener<? super Image> listener) {
            this.changes.add(listener);
        }

        @Override
        public void removeListener(InvalidationListener listener) {
            this.invalidation.remove(listener);
        }

        @Override
        public void removeListener(ChangeListener<? super Image> listener) {
            this.changes.remove(listener);
        }

        @Override
        public Image getValue() {
            return this.image;
        }
    }
}
