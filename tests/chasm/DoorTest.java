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
        require(door.ceilingHeight==128, "door did not open fully");
        require(w.hasLineOfSight(c(fromX),c(fromY),c(doorX+dx),c(doorY+dy)), "open door still blocks shots");
        require(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z)!=door &&
                (dx==0 ? (w.playerBody.z-c(doorY))*dy > 0 : (w.playerBody.x-c(doorX))*dx > 0),
                "could not cross unlocked door");
        w.loadLevel(level);
        require(!w.hasGreenKey && !w.hasRedKey && !w.hasGoldKey, "keys leaked across levels");
        require(w.getSectorDataAtPoint(c(doorX),c(doorY)).ceilingHeight==0, "door did not reset");
    }
    public static void main(String[] args) throws Exception {
        lockedDoor(0,1,0,8,12,GameWorld.ITEM_KEY_GREEN);
        lockedDoor(1,0,1,16,7,GameWorld.ITEM_KEY_RED);
        lockedDoor(2,1,0,9,9,GameWorld.ITEM_KEY_GREEN);
        // Gold-key door for the later-era maps; the three current maps are industrial.
        GameWorld w = new GameWorld();
        w.sectors = new SectorData[]{new SectorData((short)0,(short)0,(short)0,(byte)0,(byte)0,(short)8,(short)((8<<8)|6),(short)103)};
        w.playerBody.x=c(8)-(60<<16); w.playerBody.z=c(6);
        Method tick=GameWorld.class.getDeclaredMethod("updateDoors"); tick.setAccessible(true);
        tick.invoke(w); require(w.sectors[0].ceilingHeight==0, "gold door opened without key");
        w.applyItemPickup(GameWorld.ITEM_KEY_GREEN); tick.invoke(w);
        require(w.sectors[0].ceilingHeight==0, "green card opened gold door");
        w.applyItemPickup(GameWorld.ITEM_KEY_GOLD);
        for (int i=0;i<16;i++) tick.invoke(w);
        require(w.sectors[0].ceilingHeight==128, "gold key did not open door");
        System.out.println("Green/red doors block until correct card, open, pass, and reset; gold door OK");
    }
}
