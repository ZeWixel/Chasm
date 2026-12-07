package chasm;

import java.io.InputStream;
import javax.microedition.lcdui.Image;

/** Editable PNG impact sprites, scaled and clipped into the software viewport. */
final class ImpactSprites {
    private static final String[] FILES = { "/open/graphics/effects/blood.png", "/open/graphics/effects/flash.png", "/open/graphics/effects/energy.png" };
    private static final int[][] pixels = new int[3][];
    private static final int[] widths = new int[3], heights = new int[3];
    private static final boolean[] attempted = new boolean[3];
    private static final int[] MUZZLE_X = { 148, 160, 155, 173, 153, 165 };
    private static final int[] MUZZLE_Y = { 184, 151, 177, 278, 207, 188 };
    private ImpactSprites() {}

    private static void load(int type) {
        if (attempted[type]) return;
        attempted[type] = true;
        InputStream in = null;
        try {
            in = ImpactSprites.class.getResourceAsStream(FILES[type]);
            if (in == null) return;
            Image image = Image.createImage(in);
            int w = image.getWidth(), h = image.getHeight();
            if (w < 1 || h < 1 || w > 128 || h > 128) return;
            int[] data = new int[w * h]; image.getRGB(data, 0, w, 0, 0, w, h);
            widths[type] = w; heights[type] = h; pixels[type] = data;
        } catch (Exception ignored) {
        } catch (OutOfMemoryError ignored) {
        } finally { if (in != null) try { in.close(); } catch (Exception ignored) {} }
    }
    static void muzzle(int slot, int bobX, int bobY, int[] target) {
        if (slot < 0 || slot >= MUZZLE_X.length) return;
        int w = PortalRenderer.VIEWPORT_WIDTH, h = PortalRenderer.VIEWPORT_HEIGHT;
        int baseW = PortalRenderer.fastSpriteResolution ? 120 : 240;
        int baseH = PortalRenderer.fastSpriteResolution ? 144 : 288;
        int x = (w - baseW) / 2 + (MUZZLE_X[slot] + bobX) * baseW / 240;
        int y = h - baseH + (MUZZLE_Y[slot] + bobY) * baseH / 288;
        int size = Math.max(8, (slot == 1 ? 30 : 23) * baseW / 240);
        sprite(slot == 4 ? 2 : 1, x, y, size, target, false);
    }
    static void blood(int x, int y, int size, int[] target) { sprite(0, x, y, size, target, true); }
    private static void sprite(int type, int cx, int cy, int size, int[] target, boolean portalClip) {
        int w = PortalRenderer.VIEWPORT_WIDTH, h = PortalRenderer.VIEWPORT_HEIGHT;
        if (target == null || target.length < w * h || size <= 0) return;
        load(type); int[] data = pixels[type]; if (data == null) return;
        int left = cx - size / 2, top = cy - size / 2;
        int x0 = Math.max(0, left), x1 = Math.min(w, left + size);
        int y0 = Math.max(0, top), y1 = Math.min(h, top + size);
        for (int y = y0; y < y1; y++) {
            int row = ((y - top) * heights[type] / size) * widths[type];
            int pos = y * w + x0;
            for (int x = x0; x < x1; x++, pos++) {
                if (portalClip && (y < Sector.floorClip[x] || y > Sector.ceilingClip[x])) continue;
                target[pos] = WeaponSprites.blend(data[row + (x - left) * widths[type] / size], target[pos]);
            }
        }
    }
}
