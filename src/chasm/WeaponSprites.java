package chasm;

import java.io.DataInputStream;
import java.io.InputStream;

/** Pre-rendered, lossless indexed first-person weapon frames. One frame is cached. */
public final class WeaponSprites {
    private static final int MAGIC = 0x57535031; // WSP1
    private int cachedSlot = -1, cachedFrame = -1, cachedFlash = -1, cachedSize = -1;
    private int x, y, width, height, indexBytes;
    private int[] palette;
    private byte[] pixels;

    /** Frame 0 is idle; remaining frames run once during the weapon cooldown. */
    static int frameFor(int duration, int animTick) {
        if (duration <= 0 || animTick <= 0) return 0;
        if (animTick > duration) animTick = duration;
        return duration - animTick + 1;
    }

    private boolean load(int size, int slot, int frame, int flash) {
        if (size == cachedSize && slot == cachedSlot && frame == cachedFrame && flash == cachedFlash)
            return pixels != null;
        // A failed load must never display a stale frame belonging to another weapon.
        cachedSize = size; cachedSlot = slot; cachedFrame = frame; cachedFlash = flash;
        pixels = null; palette = null;
        InputStream stream = null;
        try {
            stream = WeaponSprites.class.getResourceAsStream("/weapon_sprites/" + size + "/"
                    + slot + "_" + frame + "_" + flash + ".bin");
            if (stream == null) return false;
            DataInputStream in = new DataInputStream(stream);
            if (in.readInt() != MAGIC) return false;
            int sx = in.readShort(), sy = in.readShort();
            int w = in.readUnsignedShort(), h = in.readUnsignedShort();
            int colors = in.readUnsignedShort(), bytes = in.readUnsignedByte();
            int maxWidth = size == 0 ? 256 : 136;
            int maxHeight = size == 0 ? 304 : 160;
            if (w <= 0 || h <= 0 || w > maxWidth || h > maxHeight
                    || colors < 1 || colors > 4096 || (bytes != 1 && bytes != 2)
                    || (bytes == 1 && colors > 256)) return false;
            int[] pal = new int[colors];
            for (int i = 0; i < colors; i++) {
                int r = in.readUnsignedByte(), g = in.readUnsignedByte(), b = in.readUnsignedByte();
                pal[i] = 0xff000000 | (r << 16) | (g << 8) | b;
            }
            byte[] data = new byte[w * h * bytes];
            in.readFully(data);
            // Validate indices once on load so malformed assets cannot break a frame.
            for (int i = 0; i < data.length; i += bytes) {
                int idx = data[i] & 255;
                if (bytes == 2) idx = (idx << 8) | (data[i + 1] & 255);
                if (idx >= colors) return false;
            }
            x = sx; y = sy; width = w; height = h; indexBytes = bytes;
            palette = pal; pixels = data;
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (stream != null) try { stream.close(); } catch (Exception ignored) {}
        }
    }

    /** Draws the current sprite into the world buffer; index 0 leaves pixels untouched. */
    void draw(int slot, int duration, int animTick, boolean flash, int bobX, int bobY, int[] target) {
        if (slot < 0 || slot >= 6 || target == null) return;
        int size = PortalRenderer.VIEWPORT_WIDTH == 120 && PortalRenderer.VIEWPORT_HEIGHT == 144 ? 1 : 0;
        int frame = frameFor(duration, animTick);
        if (!load(size, slot, frame, flash ? 1 : 0)) return;
        int viewW = PortalRenderer.VIEWPORT_WIDTH, viewH = PortalRenderer.VIEWPORT_HEIGHT;
        if (target.length < viewW * viewH) return;
        int left = x + bobX * viewW / 240, top = y + bobY * viewH / 288;
        int startX = left < 0 ? -left : 0, startY = top < 0 ? -top : 0;
        int endX = left + width > viewW ? viewW - left : width;
        int endY = top + height > viewH ? viewH - top : height;
        for (int py = startY; py < endY; py++) {
            int src = (py * width + startX) * indexBytes;
            int dst = (top + py) * viewW + left + startX;
            for (int px = startX; px < endX; px++) {
                int idx = pixels[src++] & 255;
                if (indexBytes == 2) idx = (idx << 8) | (pixels[src++] & 255);
                if (idx != 0) target[dst] = palette[idx];
                dst++;
            }
        }
    }
}
