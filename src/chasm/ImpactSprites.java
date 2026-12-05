package chasm;

/** Small pixel-art sprites, drawn directly into the software viewport. */
final class ImpactSprites {
    private static final String[] BLOOD = {
        "...r...r...", "....r......", ".r..rr...r.", "..rrrRrr...",
        "...rRRRr.r.", ".rrRRRRrr..", "...rRRRrr..", "..r.rrR..r.",
        ".r...r..r..", "......r....", "...r......."
    };
    private static final String[] FLASH = {
        ".....y.....", ".....y.....", ".y...Y...y.", "..y..Y..y..",
        "...yYYYy...", "yyYYWWWYYyy", "...yYYYy...", "..y..Y..y..",
        ".y...Y...y.", ".....y.....", ".....y....."
    };
    private static final String[] ENERGY = {
        ".....y.....", ".....Y.....", ".y...Y...y.", "..y.YWY.y..",
        "...YWWWY...", "yYYWWWWWYYy", "...YWWWY...", "..y.YWY.y..",
        ".y...Y...y.", ".....Y.....", ".....y....."
    };
    private static final int[] MUZZLE_X = { 148, 160, 155, 173, 153, 165 };
    private static final int[] MUZZLE_Y = { 184, 151, 177, 278, 207, 188 };

    private ImpactSprites() {}

    static void muzzle(int slot, int bobX, int bobY, int[] target) {
        if (slot < 0 || slot >= MUZZLE_X.length) return;
        int w = PortalRenderer.VIEWPORT_WIDTH, h = PortalRenderer.VIEWPORT_HEIGHT;
        int x = (MUZZLE_X[slot] + bobX) * w / 240;
        int y = (MUZZLE_Y[slot] + bobY) * h / 288;
        int size = Math.max(8, (slot == 1 ? 30 : 23) * w / 240);
        sprite(slot == 4 ? ENERGY : FLASH, x, y, size, target, false, slot == 4);
    }

    static void blood(int x, int y, int size, int[] target) {
        sprite(BLOOD, x, y, size, target, true, false);
    }

    private static void sprite(String[] pixels, int cx, int cy, int size, int[] target,
                               boolean portalClip, boolean energy) {
        int w = PortalRenderer.VIEWPORT_WIDTH, h = PortalRenderer.VIEWPORT_HEIGHT;
        if (target == null || target.length < w * h || size <= 0) return;
        int left = cx - size / 2, top = cy - size / 2;
        int x0 = Math.max(0, left), x1 = Math.min(w, left + size);
        int y0 = Math.max(0, top), y1 = Math.min(h, top + size);
        for (int y = y0; y < y1; y++) {
            String row = pixels[(y - top) * 11 / size];
            int pos = y * w + x0;
            for (int x = x0; x < x1; x++, pos++) {
                if (portalClip && (y < Sector.floorClip[x] || y > Sector.ceilingClip[x])) continue;
                char c = row.charAt((x - left) * 11 / size);
                if (c == '.') continue;
                int color = c == 'r' ? 0x8b1109 : c == 'R' ? 0xe72b15
                        : c == 'W' ? 0xfff9d1 : c == 'Y' ? (energy ? 0x80eaff : 0xffdd51)
                        : (energy ? 0x238ddc : 0xe7700b);
                target[pos] = 0xff000000 | color;
            }
        }
    }
}
