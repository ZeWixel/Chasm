package chasm;

import java.io.DataInputStream;
import java.util.Arrays;

/** Exercise every shipped sprite and compare compositing with an independent decoder. */
public final class WeaponSpritesTest {
    private static int[] decode(int size, int slot, int frame, int light, int bobX, int bobY, int background) throws Exception {
        java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                WeaponSpritesTest.class.getResourceAsStream("/weapon_sprites/offsets.txt"), "UTF-8"));
        int x0 = Integer.MIN_VALUE, y0 = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.trim().split(" +");
            if (Integer.parseInt(f[0])==size && Integer.parseInt(f[1])==slot && Integer.parseInt(f[2])==frame) {
                x0=Integer.parseInt(f[3]); y0=Integer.parseInt(f[4]); break;
            }
        }
        reader.close(); if (x0==Integer.MIN_VALUE) throw new AssertionError("missing offset");
        java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(WeaponSpritesTest.class.getResourceAsStream(
                "/weapon_sprites/" + size + "/" + slot + "_" + frame + ".png"));
        int width=image.getWidth(),height=image.getHeight();
        int vw = PortalRenderer.VIEWPORT_WIDTH, vh = PortalRenderer.VIEWPORT_HEIGHT;
        int[] out = new int[vw * vh]; Arrays.fill(out, background);
        int dx = x0 + bobX * vw / 240, dy = y0 + bobY * vh / 288;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int c=image.getRGB(x,y); int sx=dx+x, sy=dy+y;
            if ((c >>> 24)!=0 && sx>=0 && sx<vw && sy>=0 && sy<vh) out[sy*vw+sx]=WeaponSprites.blend(Texture.shadeArgb(c,light),out[sy*vw+sx]);
        }
        return out;
    }

    public static void main(String[] args) throws Exception {
        boolean source = args.length>0 && args[0].equals("source");
        GameWorld world = new GameWorld();
        for(int i=11;i<=16;i++) {
            Model3D model=world.polyRenderer.getModel(i);
            if(model==null || (source ? model.vCount==0 || model.texData==null : model.vCount!=0 || model.texData!=null))
                throw new AssertionError("wrong weapon model resources for " + (source?"offline source":"packaged game") + " id="+i);
        }
        WeaponSprites sprites = new WeaponSprites();
        int cases = 0, distinctAnimations = 0;
        int[] backgrounds = { 0x87654321, 0x11223344 };
        int[] bx = { -6, 6 }, by = { 0, 5 };
        for (int size = 0; size < 2; size++) {
            PortalRenderer.setFastResolution(size != 0);
            world.polyRenderer.shadingMode = PolyRenderer3D.SHADE_TEXTURE;
            for (int slot = 0; slot < 6; slot++) {
                int duration = GameWorld.WEAPON_COOLDOWN[slot];
                int[] idle = null;
                boolean changes = false;
                for (int frame = 0; frame <= duration; frame++) {
                    int tick = frame == 0 ? 0 : duration - frame + 1;
                    int sampled = frame == 0 ? 0 : 1 + ((frame - 1) / 2) * 2;
                    if (duration % 2 == 0 && sampled == duration - 1) sampled = duration;
                    if (WeaponSprites.frameFor(duration, tick) != sampled) throw new AssertionError("frame mapping");
                    for (int i = 0; i < 2; i++) {
                        int[] actual = new int[PortalRenderer.SCREEN_BUFFER_SIZE]; Arrays.fill(actual, backgrounds[i]);
                        sprites.draw(slot, duration, tick, 8, bx[i], by[i], actual);
                        int[] expected = decode(size, slot, sampled, 8, bx[i], by[i], backgrounds[i]);
                        if (!Arrays.equals(actual, expected)) throw new AssertionError("sprite composition " + size + "/" + slot + "/" + frame);
                        if (frame == 0 && Arrays.equals(actual, newFilled(actual.length, backgrounds[i])))
                            throw new AssertionError("empty idle sprite " + size + "/" + slot);
                        cases++;
                    }
                    int[] zero = new int[PortalRenderer.SCREEN_BUFFER_SIZE];
                    sprites.draw(slot, duration, tick, 8, 0, 0, zero);
                    if (frame == 0) idle = zero;
                    else if (!Arrays.equals(idle, zero)) changes = true;
                    // Idle and first firing frame have no reload dip: compare their
                    // visible pixels against the original textured 3D renderer.
                    if (source && frame <= 1) {
                        Model3D model = world.polyRenderer.getModel(GameWorld.WEAPON_MODEL_IDS[slot]);
                        int[] original = new int[zero.length];
                        world.polyRenderer.renderViewWeapon(model, frame == 0 ? 0 : 1, frame == 0 ? 0 : 2,
                                0, 0, 0, false, original);
                        if (!Arrays.equals(zero, original)) throw new AssertionError("baked image differs from source " + size + "/" + slot + "/" + frame);
                    }
                }
                if (!changes) throw new AssertionError("animation unchanged for weapon " + slot);
                distinctAnimations++;
            }
        }
        if (WeaponSprites.frameFor(5, 100) != 1 || WeaponSprites.frameFor(5, -1) != 0)
            throw new AssertionError("frame bounds");
        // No stale sprite may be displayed when a resource is missing.
        int[] blank = new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        sprites.draw(0, 100, 1, 8, 0, 0, blank);
        if (!Arrays.equals(blank, new int[blank.length])) throw new AssertionError("missing frame reused stale sprite");
        PortalRenderer.setFastResolution(false);
        world.loadLevel(0);
        world.weaponCooldown = 0;
        if (!world.fireWeapon()) throw new AssertionError("could not fire rifle");
        java.lang.reflect.Field animatedSlot = GameWorld.class.getDeclaredField("weaponAnimationSlot");
        animatedSlot.setAccessible(true);
        if (animatedSlot.getInt(world) != 0 || world.weaponAnimTick != GameWorld.WEAPON_COOLDOWN[0])
            throw new AssertionError("shot animation not started");
        world.muzzleFlashTimer = 0;
        world.weaponAnimTick = 2;
        int[] shot = new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        world.render3DView(shot);
        animatedSlot.setInt(world, -1);
        int[] idleWorld = new int[shot.length];
        world.render3DView(idleWorld);
        if (Arrays.equals(shot, idleWorld)) throw new AssertionError("world did not draw weapon animation");
        world.weaponOwned[1] = true;
        world.switchWeapon(1);
        if (world.curWeapon != 1) throw new AssertionError("weapon switching failed");
        // Switching should not borrow the previous slot's animation or flash.
        animatedSlot.setInt(world, 0);
        world.muzzleFlashTimer = 1;
        int[] switched = new int[shot.length];
        world.render3DView(switched);
        animatedSlot.setInt(world, -1);
        int[] switchedIdle = new int[shot.length];
        world.render3DView(switchedIdle);
        if (!Arrays.equals(switched, switchedIdle)) throw new AssertionError("old weapon animation leaked after switch");
        int[] dark = new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        int[] bright = new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        sprites.draw(0, 0, 0, 3, 0, 0, dark);
        sprites.draw(0, 0, 0, 15, 0, 0, bright);
        long darkSum = 0, brightSum = 0;
        for (int i = 0; i < dark.length; i++) {
            darkSum += ((dark[i] >> 16) & 255) + ((dark[i] >> 8) & 255) + (dark[i] & 255);
            brightSum += ((bright[i] >> 16) & 255) + ((bright[i] >> 8) & 255) + (bright[i] & 255);
        }
        if (!(darkSum < brightSum)) throw new AssertionError("sector light does not darken weapon sprite");
        System.out.println("Weapon sprites: " + cases + " transparent/clipped compositions; " + distinctAnimations + " animated weapon/resolution pairs; " + (source?"source renders match":"runtime pack has no weapon models"));
    }

    private static int[] newFilled(int length, int color) {
        int[] result = new int[length]; Arrays.fill(result, color); return result;
    }
}
