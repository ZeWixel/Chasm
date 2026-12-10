package chasm;

import java.util.Arrays;

/** Check loaded C3B floor/ceiling bindings, not only manifest text. */
public final class CampaignMaterialsTest {
    private static void require(boolean b, String msg) { if (!b) throw new AssertionError(msg); }
    private static int c(int n) { return ((n - 7) * 96 + 48) << 16; }
    private static void floor(GameWorld w, int x, int y, int expected) {
        SectorData s = w.getSectorDataAtPoint(c(x), c(y));
        require(s != null && (s.ceilingTextureId & 255) == expected,
                "wrong physical floor at " + x + "," + y);
    }
    public static void main(String[] args) throws Exception {
        GameWorld w = new GameWorld();
        for (int level=0; level<GameWorld.NUM_LEVELS; level++) {
            require(GameWorld.levelDisplayName(level).equals((level+1) + ". " + GameWorld.LEVEL_NAMES[level]), "level number");
            w.loadLevel(level);
            String material = level < 4 ? "materials" : level < 8 ? "egypt" : level < 12 ? "medieval" : "future";
            CustomMaterialSet set = CustomMaterialSet.load("/textures/custom/campaign/" + material + ".c3m");
            for (int i=0; i<w.sectors.length; i++) {
                SectorData s = w.sectors[i];
                // Legacy renderer field names are inverted: ceilingTexture is the physical floor.
                int floorSlot = s.ceilingTextureId & 255;
                int ceilingSlot = s.floorTextureId & 255;
                require(level < 4 || level >= 12 ? floorSlot==1 || floorSlot==2 || floorSlot==4 || floorSlot==5 || (level>=12 && floorSlot==39)
                        : level < 8 ? floorSlot==1 || floorSlot==3 || floorSlot==39
                        : floorSlot==1 || floorSlot==3 || floorSlot==4, "invalid floor slot level " + (level+1));
                if (level>=12) require(floorSlot!=2, "future ceiling lights used as floor");
                require(s.ceilingTexture != null && Arrays.equals(s.ceilingTexture.pixelData, set.getFlatTexture(floorSlot).pixelData), "incorrect floor binding");
                if (ceilingSlot == 51) require(s.floorTexture == null, "sky ceiling has a texture");
                else require((ceilingSlot == 2 || (level>=8 && level<12 && ceilingSlot==5)) && s.floorTexture != null && Arrays.equals(s.floorTexture.pixelData, set.getFlatTexture(ceilingSlot).pixelData), "incorrect ceiling binding");
            }
            if (level == 8) {
                floor(w,12,12,1); // cobbled street
                floor(w,3,8,3);   // library
                floor(w,3,14,3);  // inn
                require((w.getSectorDataAtPoint(c(3),c(8)).floorTextureId & 255)==5, "library beam ceiling");
                require((w.getSectorDataAtPoint(c(3),c(14)).floorTextureId & 255)==5, "inn beam ceiling");
                floor(w,13,2,4);  // temple
            }
        }
        System.out.println("All mission numbers and physical floor/ceiling materials verified");
    }
}
