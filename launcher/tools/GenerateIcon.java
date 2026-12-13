import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/** Generates the Windows icon from the current Centuria PNG, never a fallback letter.
 * Run from launcher: java tools/GenerateIcon.java [output.ico] [logo.png]. */
public final class GenerateIcon {

    private static final int[] SIZES = {256, 64, 48, 32, 16};

    public static void main(String[] args) throws Exception {
        Path output = Path.of(args.length > 0 ? args[0] : "centuria.ico");
        Path input = Path.of(args.length > 1 ? args[1] : "src/main/resources/images/centuria-logo.png");

        BufferedImage logo = ImageIO.read(input.toFile());
        if (logo == null) {
            throw new IllegalStateException("Not a readable image: " + input);
        }

        byte[][] entries = new byte[SIZES.length][];
        for (int i = 0; i < SIZES.length; i++) {
            entries[i] = pngBytes(renderSquare(logo, SIZES[i]));
        }

        // ICO container: 6-byte header + 16 bytes per directory entry.
        int dataOffset = 6 + 16 * SIZES.length;
        int total = dataOffset;
        for (byte[] entry : entries) {
            total += entry.length;
        }

        ByteBuffer out = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) 0);              // reserved
        out.putShort((short) 1);              // type: icon
        out.putShort((short) SIZES.length);   // entry count

        int offset = dataOffset;
        for (int i = 0; i < SIZES.length; i++) {
            int s = SIZES[i];
            out.put((byte) (s >= 256 ? 0 : s));   // width (0 = 256)
            out.put((byte) (s >= 256 ? 0 : s));   // height
            out.put((byte) 0);                    // palette size
            out.put((byte) 0);                    // reserved
            out.putShort((short) 1);              // color planes
            out.putShort((short) 32);             // bits per pixel
            out.putInt(entries[i].length);        // data size
            out.putInt(offset);                   // data offset
            offset += entries[i].length;
        }
        for (byte[] entry : entries) {
            out.put(entry);
        }

        Files.write(output, out.array());
        System.out.println("Wrote " + output + " (" + total
                + " bytes, " + SIZES.length + " sizes from " + input + ")");
    }

    /** Fits the logo onto a transparent square canvas of exactly {@code size}. */
    private static BufferedImage renderSquare(BufferedImage logo, int size) {
        BufferedImage canvas = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int side = Math.min(logo.getWidth(), logo.getHeight());
        int sx = (logo.getWidth() - side) / 2;
        int sy = (logo.getHeight() - side) / 2;
        g.drawImage(logo, 0, 0, size, size, sx, sy, sx + side, sy + side, null);
        g.dispose();
        return canvas;
    }

    private static byte[] pngBytes(BufferedImage image) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        ImageIO.write(image, "png", buffer);
        return buffer.toByteArray();
    }
}
