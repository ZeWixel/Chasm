package chasm;

import java.io.InputStream;
import javax.microedition.lcdui.Image;

/** Editable transparent PNG weapon frames with a small text offset table. */
public final class WeaponSprites {
    private static final int FRAMES = 32;
    private static final int ENTRIES = 2 * 6 * FRAMES * 2;
    private final int[] offsetsX = new int[ENTRIES], offsetsY = new int[ENTRIES];
    private boolean offsetsLoaded;
    private int cachedSlot = -1, cachedFrame = -1, cachedFlash = -1, cachedSize = -1;
    private int x, y, width, height;
    private int[] pixels;

    static int frameFor(int duration, int animTick) {
        if (duration <= 0 || animTick <= 0) return 0;
        if (animTick > duration) animTick = duration;
        // Hold each baked shot pose for two ticks, retaining the final pose
        // even for an even cooldown. The cooldown itself is unchanged.
        int phase = duration - animTick + 1;
        int sampled = ((phase - 1) / 2) * 2 + 1;
        return duration % 2 == 0 && sampled == duration - 1 ? duration : sampled;
    }
    private static int key(int size, int slot, int frame, int flash) {
        return (((size * 6 + slot) * FRAMES + frame) * 2 + flash);
    }
    private void parseOffsetLine(String line) {
        line = line.trim();
        if (line.length() == 0 || line.charAt(0) == '#') return;
        int[] vals = new int[6]; int pos = 0;
        try {
            for (int i = 0; i < vals.length; i++) {
                while (pos < line.length() && line.charAt(pos) == ' ') pos++;
                int start = pos;
                while (pos < line.length() && line.charAt(pos) != ' ') pos++;
                vals[i] = Integer.parseInt(line.substring(start, pos));
            }
            if (vals[0] < 0 || vals[0] > 1 || vals[1] < 0 || vals[1] >= 6 || vals[2] < 0 || vals[2] >= FRAMES || vals[3] < 0 || vals[3] > 1
                    || vals[4] < -512 || vals[4] > 512 || vals[5] < -512 || vals[5] > 512) return;
            int k = key(vals[0], vals[1], vals[2], vals[3]);
            offsetsX[k] = vals[4]; offsetsY[k] = vals[5];
        } catch (Exception ignored) {}
    }
    private void loadOffsets() {
        if (offsetsLoaded) return;
        offsetsLoaded = true;
        for (int i = 0; i < ENTRIES; i++) offsetsX[i] = Integer.MIN_VALUE;
        InputStream in = null;
        try {
            in = WeaponSprites.class.getResourceAsStream("/weapon_sprites/offsets.txt");
            if (in == null) return;
            StringBuffer line = new StringBuffer(); int b;
            while ((b = in.read()) >= 0) {
                if (b == '\n') { parseOffsetLine(line.toString()); line.setLength(0); }
                else if (b != '\r' && line.length() < 160) line.append((char)b);
            }
            if (line.length() > 0) parseOffsetLine(line.toString());
        } catch (Exception ignored) {
        } finally { if (in != null) try { in.close(); } catch (Exception ignored) {} }
    }
    private boolean load(int size, int slot, int frame, int flash) {
        if (size == cachedSize && slot == cachedSlot && frame == cachedFrame && flash == cachedFlash) return pixels != null;
        cachedSize = size; cachedSlot = slot; cachedFrame = frame; cachedFlash = flash;
        pixels = null;
        if (frame < 0 || frame >= FRAMES) return false;
        loadOffsets(); int k = key(size, slot, frame, flash);
        if (offsetsX[k] == Integer.MIN_VALUE) return false;
        InputStream in = null;
        try {
            in = WeaponSprites.class.getResourceAsStream("/weapon_sprites/" + size + "/" + slot + "_" + frame + "_" + flash + ".png");
            if (in == null) return false;
            Image image = Image.createImage(in);
            int w = image.getWidth(), h = image.getHeight();
            int maxWidth = size == 0 ? 256 : 136, maxHeight = size == 0 ? 304 : 160;
            if (w <= 0 || h <= 0 || w > maxWidth || h > maxHeight) return false;
            int[] argb = new int[w * h];
            image.getRGB(argb, 0, w, 0, 0, w, h);
            x = offsetsX[k]; y = offsetsY[k]; width = w; height = h; pixels = argb;
            return true;
        } catch (Exception ignored) { return false; }
        catch (OutOfMemoryError ignored) { return false; }
        finally { if (in != null) try { in.close(); } catch (Exception ignored) {} }
    }

    /** Shared alpha compositing for editable PNG sprites. */
    static int blend(int src, int dst) {
        int a = src >>> 24;
        if (a == 0) return dst;
        if (a == 255) return src;
        int inv = 255 - a;
        int r = (((src >> 16) & 255) * a + ((dst >> 16) & 255) * inv + 127) / 255;
        int g = (((src >> 8) & 255) * a + ((dst >> 8) & 255) * inv + 127) / 255;
        int b = ((src & 255) * a + (dst & 255) * inv + 127) / 255;
        return 0xff000000 | r << 16 | g << 8 | b;
    }
    void draw(int slot, int duration, int animTick, boolean flash, int bobX, int bobY, int[] target) {
        if (slot < 0 || slot >= 6 || target == null) return;
        int size = PortalRenderer.fastSpriteResolution ? 1 : 0;
        if (!load(size, slot, frameFor(duration, animTick), flash ? 1 : 0)) return;
        int viewW = PortalRenderer.VIEWPORT_WIDTH, viewH = PortalRenderer.VIEWPORT_HEIGHT;
        if (target.length < viewW * viewH) return;
        // Sprites are baked at fixed dimensions: anchor them to the centre
        // and bottom without stretching when the viewport aspect changes.
        int baseW = size == 0 ? 240 : 120, baseH = size == 0 ? 288 : 144;
        int left = x + (viewW - baseW) / 2 + bobX * baseW / 240;
        int top = y + viewH - baseH + bobY * baseH / 288;
        int startX = left < 0 ? -left : 0, startY = top < 0 ? -top : 0;
        int endX = left + width > viewW ? viewW - left : width;
        int endY = top + height > viewH ? viewH - top : height;
        for (int py = startY; py < endY; py++) {
            int src = py * width + startX, dst = (top + py) * viewW + left + startX;
            for (int px = startX; px < endX; px++, src++, dst++) target[dst] = blend(pixels[src], target[dst]);
        }
    }
}
