package chasm;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Desktop-only offline renderer; game runtime never calls this. */
public final class WeaponSpriteBake {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("output directory required");
        GameWorld world = new GameWorld();
        PolyRenderer3D renderer = world.polyRenderer;
        File output = new File(args[0]);
        output.mkdirs();
        java.io.PrintWriter manifest = new java.io.PrintWriter(new File(output, "durations.txt"), "UTF-8");
        for (int i = 0; i < GameWorld.WEAPON_COOLDOWN.length; i++) manifest.println(GameWorld.WEAPON_COOLDOWN[i]);
        manifest.close();
        renderer.shadingMode = PolyRenderer3D.SHADE_TEXTURE;
        for (int fast = 0; fast < 2; fast++) {
            // Restore viewport first: setFastResolution compares current width.
            PortalRenderer.setFastResolution(fast != 0);
            int width = PortalRenderer.VIEWPORT_WIDTH, height = PortalRenderer.VIEWPORT_HEIGHT;
            // Pad the raster target while retaining the original projection centre
            // and focal length. This preserves off-screen edges during weapon bob.
            PortalRenderer.VIEWPORT_WIDTH = width + 16;
            PortalRenderer.VIEWPORT_HEIGHT = height + 16;
            int rasterWidth = width + 16, rasterHeight = height + 16;
            int padX = (8 * 240 + rasterWidth - 1) / rasterWidth;
            int padY = (8 * 288 + rasterHeight - 1) / rasterHeight;
            for (int slot = 0; slot < GameWorld.WEAPON_COOLDOWN.length; slot++) {
                Model3D model = renderer.getModel(GameWorld.WEAPON_MODEL_IDS[slot]);
                if (model == null || model.fCount < 2) throw new IllegalStateException("Missing weapon frames: " + slot);
                int duration = GameWorld.WEAPON_COOLDOWN[slot];
                for (int frame = 0; frame <= duration; frame++) {
                    // Same sampling as WeaponSprites.frameFor; keep idle and
                    // the final recovery pose while holding shots for two ticks.
                    if (frame > 0 && frame != WeaponSprites.frameFor(duration, duration - frame + 1)) continue;
                    int frameA = 0, frameB = 0, interp = 0;
                    if (frame > 0) {
                        int phase = frame - 1;
                        int progress = (phase << 8) / duration;
                        int scaled = progress * (model.fCount - 1);
                        frameA = 1 + (scaled >> 8);
                        frameB = frameA + 1;
                        if (frameA >= model.fCount) frameA = model.fCount - 1;
                        if (frameB >= model.fCount) frameB = 0;
                        interp = scaled & 255;
                    }
                    for (int flash = 0; flash < 2; flash++) {
                        int[] pixels = new int[rasterWidth * rasterHeight];
                        renderer.renderViewWeapon(model, frameA, frameB, interp, padX, padY, flash != 0, pixels);
                        BufferedImage image = new BufferedImage(rasterWidth, rasterHeight, BufferedImage.TYPE_INT_ARGB);
                        image.setRGB(0, 0, rasterWidth, rasterHeight, pixels, 0, rasterWidth);
                        File file = new File(args[0], fast + "/" + slot + "_" + frame + "_" + flash + ".png");
                        file.getParentFile().mkdirs();
                        ImageIO.write(image, "png", file);
                    }
                }
            }
        }
    }
}
