package javax.microedition.lcdui;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Desktop test shim: the suite's MIDP API stubs do not implement PNG decoding. */
public final class Image {
    private final BufferedImage image;
    private Image(BufferedImage image) { this.image = image; }
    public static Image createImage(InputStream in) throws IOException {
        BufferedImage img = ImageIO.read(in);
        if (img == null) throw new IOException("invalid image");
        return new Image(img);
    }
    public static Image createImage(String path) throws IOException {
        InputStream in = Image.class.getResourceAsStream(path);
        if (in == null) throw new IOException("missing image");
        try { return createImage(in); } finally { in.close(); }
    }
    public int getWidth() { return image.getWidth(); }
    public int getHeight() { return image.getHeight(); }
    public void getRGB(int[] dst, int offset, int scanlength, int x, int y, int w, int h) {
        image.getRGB(x, y, w, h, dst, offset, scanlength);
    }
}
