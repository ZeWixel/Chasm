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
    private static void ceiling(GameWorld w, int x, int y, int expected) {
        SectorData s = w.getSectorDataAtPoint(c(x), c(y));
        require(s != null && (s.floorTextureId & 255) == expected,
                "wrong physical ceiling at " + x + "," + y);
    }
    public static void main(String[] args) throws Exception {
        GameWorld w = new GameWorld();
        for (int level=0; level<GameWorld.NUM_LEVELS; level++) {
            require(GameWorld.levelDisplayName(level).equals((level+1) + ". " + GameWorld.LEVEL_NAMES[level]), "level number");
            w.loadLevel(level);
            String material = level < 4 ? "materials" : level < 8 ? "egypt" : level < 12 ? "medieval" : "future";
            CustomMaterialSet set = CustomMaterialSet.load("/textures/campaign/" + material + ".c3m");
            int minLight = 16, maxLight = 0;
            for (int i=0; i<w.sectors.length; i++) {
                SectorData s = w.sectors[i];
                int light = s.getLightLevel();
                if (light < minLight) minLight = light;
                if (light > maxLight) maxLight = light;
                int fs = s.ceilingTextureId & 255;
                int cs = s.floorTextureId & 255;
                if (cs == 51) require(light >= 12, "sky sector too dark level " + (level+1));
                if (fs == 39) require(light >= 12, "lava sector too dark level " + (level+1));
                // Legacy renderer field names are inverted: ceilingTexture is the physical floor.
                int floorSlot = s.ceilingTextureId & 255;
                int ceilingSlot = s.floorTextureId & 255;
                require(level == 0 ? floorSlot==1 || floorSlot==2 || floorSlot==6 || floorSlot==10 || floorSlot==17 || floorSlot==18 || floorSlot==19 || floorSlot==21
                        : level == 2 ? floorSlot==1 || floorSlot==2 || (floorSlot>=7 && floorSlot<=13)
                        : level == 3 ? floorSlot==1 || floorSlot==2 || (floorSlot>=7 && floorSlot<=12)
                        : (level == 4 || level == 5) ? floorSlot==1 || floorSlot==3 || floorSlot==39 || (floorSlot>=7 && floorSlot<=11)
                        : (level == 6 || level == 7) ? floorSlot==1 || floorSlot==3 || floorSlot==39 || (floorSlot>=7 && floorSlot<=14)
                        : level < 4 ? floorSlot==(ceilingSlot==51 ? 2 : 1)
                        : level >= 12 ? floorSlot==1 || floorSlot==4 || floorSlot==5 || floorSlot==39
                        : level < 8 ? floorSlot==1 || floorSlot==3 || floorSlot==39
                        : floorSlot==1 || floorSlot==3 || floorSlot==4, "wrong floor for setting level " + (level+1) + " sector " + i);
                if (level>=12) require(floorSlot!=2, "future ceiling lights used as floor");
                require(s.ceilingTexture != null && Arrays.equals(s.ceilingTexture.pixelData, set.getFlatTexture(floorSlot).pixelData), "incorrect floor binding");
                if (ceilingSlot == 51) require(s.floorTexture == null, "sky ceiling has a texture");
                else require((ceilingSlot == 2 || (level == 0 && (ceilingSlot==7 || ceilingSlot==14 || ceilingSlot==23 || ceilingSlot==29)) || ((level == 2 || level == 3) && ceilingSlot>=6 && ceilingSlot<=11) || ((level == 4 || level == 5) && ceilingSlot>=6 && ceilingSlot<=10) || ((level == 6 || level == 7) && ceilingSlot>=6 && ceilingSlot<=13) || (level>=8 && level<12 && ceilingSlot==5)) && s.floorTexture != null && Arrays.equals(s.floorTexture.pixelData, set.getFlatTexture(ceilingSlot).pixelData), "incorrect ceiling binding");
            }
            if (level < 4) {
                // Dark gaps between industrial fixtures should contrast with their
                // bright pools; sky and lava sectors remain protected above.
                require(minLight <= 7 && maxLight >= 12,
                        "industrial lighting lacks dark unlit areas or bright fixtures level " + (level+1)
                                + " (min=" + minLight + ", max=" + maxLight + ")");
            } else {
                require(maxLight - minLight >= 3, "sector lighting has no contrast level " + (level+1));
            }
            if (level == 0) {
                floor(w,3,14,2); // rain-soaked service apron
                floor(w,4,4,6);  // brick office wing
                floor(w,9,4,10); // control room
                floor(w,18,10,19); // lit side machinery room
                floor(w,10,18,21); // power chamber
                ceiling(w,9,4,7);   // control-room panels
                ceiling(w,18,4,23); // turbine lamps
                ceiling(w,18,10,29); // side-room luminaire
                ceiling(w,10,18,23); // power chamber lights
                ceiling(w,18,18,14); // service tunnel
                int phantomLights=0;
                for (int p=0;p<w.propCount;p++) if (w.propModelId[p]==GameWorld.PHANTOM_LIGHT_MODEL) phantomLights++;
                require(phantomLights==0,"M01 has no Phantom encounter");
            }
            if (level == 1) {
                floor(w,3,13,2); // outdoor entry apron
                floor(w,8,12,1); // guard post before the green-key gate
            }
            if (level == 2) {
                floor(w,4,2,7); ceiling(w,4,2,6);   // entry service corridor
                floor(w,12,2,8); ceiling(w,12,2,7); // north control rooms
                floor(w,4,8,9); ceiling(w,4,8,8);   // west maintenance wing
                floor(w,12,8,10); ceiling(w,12,8,9);// reactor access
                floor(w,17,6,11); ceiling(w,17,6,6);// east equipment bay
                floor(w,4,17,12); ceiling(w,4,17,10);// generator rooms
                floor(w,10,18,13); ceiling(w,10,18,11);// control chamber
            }
            if (level == 3) {
                floor(w,2,14,7); ceiling(w,2,14,6);  // entry chamber
                floor(w,8,8,8); ceiling(w,8,8,7);   // upper shrine
                floor(w,8,12,9); ceiling(w,8,12,8); // connector passage
                floor(w,13,13,10); ceiling(w,13,13,9); // raised key bridge
                floor(w,16,11,11); ceiling(w,16,11,10); // fan hall
                floor(w,19,11,12); ceiling(w,19,11,11); // sarcophagus chamber
                int luminous = 0;
                for (int p=0;p<w.propCount;p++) if (w.propModelId[p]==GameWorld.PHANTOM_LIGHT_MODEL) luminous++;
                require(luminous==3,"M04 needs three luminous set-dressing fixtures");
            }
            if (level == 4) {
                floor(w,3,1,7); ceiling(w,3,1,6);    // northern gallery
                floor(w,11,4,8); ceiling(w,11,4,7);  // raised key chamber
                floor(w,20,3,9); ceiling(w,20,3,8);  // upper tomb annex
                floor(w,14,10,10); ceiling(w,14,10,9); // central tomb hall
                floor(w,15,18,11); ceiling(w,15,18,10); // lower crypt wing
                int phantomLights=0;
                for (int p=0;p<w.propCount;p++) if (w.propModelId[p]==GameWorld.PHANTOM_LIGHT_MODEL) phantomLights++;
                require(phantomLights==0,"M05 has no Phantom encounter");
            }
            if (level == 5) {
                floor(w,2,1,7); ceiling(w,2,1,6);    // western sanctuary
                floor(w,11,2,8); ceiling(w,11,2,7);  // upper key route
                floor(w,20,2,9); ceiling(w,20,2,8);  // side gallery
                floor(w,1,7,10); ceiling(w,1,7,9);   // west vault
                floor(w,17,10,9); ceiling(w,17,10,7); // eastern crypt
                floor(w,7,21,11); ceiling(w,7,21,9); // lower maze
                int phantomLights=0;
                for (int p=0;p<w.propCount;p++) if (w.propModelId[p]==GameWorld.PHANTOM_LIGHT_MODEL) phantomLights++;
                require(phantomLights==0,"M06 has no Phantom encounter");
            }
            if (level == 6) {
                floor(w,2,1,7); ceiling(w,2,1,6);     // upper west burial suite
                floor(w,9,2,9); ceiling(w,9,2,8);     // upper central sanctuary
                floor(w,1,7,13); ceiling(w,1,7,12);   // west crypt corridor
                floor(w,8,8,10); ceiling(w,8,8,9);    // lava-side gallery
                floor(w,12,8,11); ceiling(w,12,8,10);// eastern gallery
                floor(w,10,12,39); ceiling(w,10,12,11);// lava basin lining
                floor(w,2,14,10); ceiling(w,2,14,9); // start hall
                floor(w,16,12,14); ceiling(w,16,12,13);// exit chamber
                floor(w,3,20,11); ceiling(w,3,20,10);// southern crypt
                int phantomLights=0;
                for (int p=0;p<w.propCount;p++) if (w.propModelId[p]==GameWorld.PHANTOM_LIGHT_MODEL) phantomLights++;
                require(phantomLights==0,"M07 has no Phantom encounter");
            }
            if (level == 7) {
                floor(w,2,2,8); ceiling(w,2,2,6);      // hidden upper crypt
                floor(w,2,6,7); ceiling(w,2,6,8);      // western temple nave
                floor(w,14,10,13); ceiling(w,14,10,12); // central Sphinx hall
                floor(w,20,8,14); ceiling(w,20,8,11); // eastern tomb suite
                floor(w,12,20,11); ceiling(w,12,20,13); // lower gallery
                floor(w,12,23,12); ceiling(w,12,23,7); // sunken shrine
                floor(w,20,4,1);                       // open courtyard sand
                int phantomLights=0;
                for (int p=0;p<w.propCount;p++) if (w.propModelId[p]==GameWorld.PHANTOM_LIGHT_MODEL) phantomLights++;
                require(phantomLights==0,"M08 must not contain Phantom boss-trap lights");
            }
            if (level == 8) {
                floor(w,14,17,1); // open street beyond the gate
                floor(w,7,6,3);   // raised cache in the starting abode
                floor(w,10,10,3); // library
                floor(w,18,10,3); // inn
                floor(w,6,13,4);  // second library
                floor(w,18,14,4); // temple key dais
                ceiling(w,7,6,5); ceiling(w,18,14,5);
            }
        }
        System.out.println("All mission numbers and physical floor/ceiling materials verified");
    }
}
