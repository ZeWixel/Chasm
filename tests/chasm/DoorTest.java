package chasm;

import java.lang.reflect.Method;

/** Exercise locked doors in actual C3B geometry and all three key types. */
public final class DoorTest {
    private static void require(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static void lockedDoor(int level, int dx, int dy, int fromX, int fromY, int key) {
        GameWorld w = new GameWorld(); w.loadLevel(level);
        for (int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        int doorX=fromX+dx, doorY=fromY+dy;
        SectorData door=w.getSectorDataAtPoint(c(doorX),c(doorY));
        require(GameWorld.isDoorSector(door), "no door level " + level);
        w.playerBody.x=c(fromX); w.playerBody.z=c(fromY); w.playerBody.rotation=0;
        require(door.ceilingHeight==door.floorHeight, "door must start closed");
        require(!w.hasLineOfSight(c(fromX),c(fromY),c(doorX+dx),c(doorY+dy)), "closed door must block shots");
        for (int i=0;i<28;i++) { w.movePlayer(dy*(6<<16),dx*(6<<16),0); w.updateTick(); }
        require(door.ceilingHeight==door.floorHeight, "locked door opened without its key");
        int wrong = key == GameWorld.ITEM_KEY_GREEN ? GameWorld.ITEM_KEY_RED : GameWorld.ITEM_KEY_GREEN;
        w.applyItemPickup(wrong);
        for (int i=0;i<10;i++) w.updateTick();
        require(door.ceilingHeight==door.floorHeight, "wrong card opened the door");
        require(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z)!=door, "walked through locked door");
        require(w.applyItemPickup(key), "could not collect key");
        for (int i=0;i<45;i++) { w.movePlayer(dy*(6<<16),dx*(6<<16),0); w.updateTick(); }
        require(door.ceilingHeight==door.openCeilingHeight, "door did not open fully");
        require(w.hasLineOfSight(c(fromX),c(fromY),c(doorX+dx),c(doorY+dy)), "open door still blocks shots");
        require(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z)!=door &&
                (dx==0 ? (w.playerBody.z-c(doorY))*dy > 0 : (w.playerBody.x-c(doorX))*dx > 0),
                "could not cross unlocked door");
        w.loadLevel(level);
        require(!w.hasGreenKey && !w.hasRedKey && !w.hasGoldKey, "keys leaked across levels");
        door=w.getSectorDataAtPoint(c(doorX),c(doorY));
        require(door.ceilingHeight==door.floorHeight, "door did not reset");
    }
    public static void main(String[] args) throws Exception {
        lockedDoor(0,1,0,8,12,GameWorld.ITEM_KEY_GREEN);
        lockedDoor(1,0,1,16,7,GameWorld.ITEM_KEY_RED);
        lockedDoor(2,1,0,9,9,GameWorld.ITEM_KEY_GREEN);
        // The city gate is a real gold door after a level-floor covered passage.
        GameWorld city = new GameWorld(); city.loadLevel(8);
        for (int i=0;i<city.monCount;i++) city.monState[i]=GameWorld.MSTATE_INACTIVE;
        SectorData gate=city.getSectorDataAtPoint(c(17),c(12));
        require(GameWorld.isDoorSector(gate) && gate.ceilingHeight==gate.floorHeight, "city gate missing/initially open");
        city.playerBody.x=c(17)+(60<<16); city.playerBody.z=c(12);
        for (int i=0;i<32;i++) city.updateTick();
        require(gate.ceilingHeight==gate.floorHeight, "city gate opened without gold key");
        city.applyItemPickup(GameWorld.ITEM_KEY_GREEN);
        for (int i=0;i<20;i++) city.updateTick();
        require(gate.ceilingHeight==gate.floorHeight, "city gate opened with green card");
        city.applyItemPickup(GameWorld.ITEM_KEY_GOLD);
        for (int i=0;i<20;i++) city.updateTick();
        require(gate.ceilingHeight==gate.openCeilingHeight, "city gate did not open with gold key");
        city.loadLevel(8);
        require(!city.hasGoldKey && city.getSectorDataAtPoint(c(17),c(12)).ceilingHeight==0, "city gate/key did not reset");
        // Also exercise gold door handling independently of level geometry.
        GameWorld w = new GameWorld();
        w.sectors = new SectorData[]{new SectorData((short)0,(short)0,(short)128,(byte)0,(byte)0,(short)8,(short)((8<<8)|6),(short)103)};
        w.sectors[0].ceilingHeight=0;
        w.playerBody.x=c(8)-(60<<16); w.playerBody.z=c(6);
        Method tick=GameWorld.class.getDeclaredMethod("updateDoors"); tick.setAccessible(true);
        tick.invoke(w); require(w.sectors[0].ceilingHeight==0, "gold door opened without key");
        w.applyItemPickup(GameWorld.ITEM_KEY_GREEN); tick.invoke(w);
        require(w.sectors[0].ceilingHeight==0, "green card opened gold door");
        w.applyItemPickup(GameWorld.ITEM_KEY_GOLD);
        for (int i=0;i<16;i++) tick.invoke(w);
        require(w.sectors[0].ceilingHeight==128, "gold key did not open door");
        System.out.println("Green/red doors block until correct card, open, pass, and reset; gold door and city gate OK");
    }
}
