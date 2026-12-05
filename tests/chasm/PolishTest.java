package chasm;

import java.util.Arrays;

/** Effects, clipping and campaign soundtrack routing at both viewport sizes. */
public final class PolishTest {
    private static void check(boolean b, String message) { if (!b) throw new AssertionError(message); }
    private static int changed(int[] pixels) {
        int n = 0; for (int i = 0; i < pixels.length; i++) if (pixels[i] != 0x12345678) n++; return n;
    }
    private static void sprites(boolean fast) {
        PortalRenderer.setFastResolution(fast);
        int w = PortalRenderer.VIEWPORT_WIDTH, h = PortalRenderer.VIEWPORT_HEIGHT;
        int[] pixels = new int[w * h];
        Sector.resetClipArrays();
        for (int slot = 0; slot < 6; slot++) {
            Arrays.fill(pixels, 0x12345678);
            ImpactSprites.muzzle(slot, 0, 0, pixels);
            check(changed(pixels) > 8, "muzzle not visible: " + slot + ", fast=" + fast);
        }
        for (int x = 0; x < w; x++) { Sector.floorClip[x] = 0; Sector.ceilingClip[x] = (short)(h - 1); }
        Arrays.fill(pixels, 0x12345678);
        ImpactSprites.blood(w / 2, h / 2, 20, pixels);
        check(changed(pixels) > 20 && changed(pixels) < 400, "blood sprite transparency");
        for (int x = 0; x < w; x++) { Sector.floorClip[x] = 0; Sector.ceilingClip[x] = 0; }
        Arrays.fill(pixels, 0x12345678);
        ImpactSprites.blood(w / 2, h / 2, 20, pixels);
        check(changed(pixels) == 0, "blood visible through wall");
        ImpactSprites.blood(-500, -500, 52, pixels);
        check(changed(pixels) == 0, "offscreen blood visible");
    }
    public static void main(String[] args) {
        for (int level = 0; level < 16; level++)
            check(ChasmCanvas.musicTrackForLevel(level) == 1 + level / 4, "wrong track " + level);
        sprites(false); sprites(true); PortalRenderer.setFastResolution(false);
        GameWorld w = new GameWorld(); w.loadLevel(0);
        int monster = 0;
        int hp = w.monHP[monster];
        w.damageMonster(monster, 0);
        check(w.monHP[monster] == hp && w.monPainTimer[monster] == 0, "zero damage caused blood");
        w.damageMonster(monster, 1);
        check(w.monHP[monster] == hp - 1 && w.monPainTimer[monster] > 0, "damage has no impact");
        for (int i = 0; i < 4; i++) w.updateTick();
        check(w.monPainTimer[monster] == 0, "blood does not expire");
        System.out.println("Campaign music and transparent, clipped impact sprites OK in both resolutions");
    }
}
