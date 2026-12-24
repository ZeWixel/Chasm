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
        int closedProgress = dx==0 ? (w.playerBody.z-c(doorY))*dy : (w.playerBody.x-c(doorX))*dx;
        require(closedProgress < (48<<16), "walked through locked door");
        require(w.applyItemPickup(key), "could not collect key");
        for (int i=0;i<45;i++) { w.movePlayer(dy*(6<<16),dx*(6<<16),0); w.updateTick(); }
        require(door.ceilingHeight==door.openCeilingHeight, "door did not open fully");
        if (level != 2) require(w.hasLineOfSight(c(fromX),c(fromY),c(doorX+dx),c(doorY+dy)), "open door still blocks shots");
        require(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z)!=door &&
                (dx==0 ? (w.playerBody.z-c(doorY))*dy > 0 : (w.playerBody.x-c(doorX))*dx > 0),
                "could not cross unlocked door");
        w.loadLevel(level);
        require(!w.hasGreenKey && !w.hasRedKey && !w.hasGoldKey, "keys leaked across levels");
        door=w.getSectorDataAtPoint(c(doorX),c(doorY));
        require(door.ceilingHeight==door.floorHeight, "door did not reset");
    }
    private static void wideEdge(int level, int x, int y, int dx, int dy, int offset, int key) {
        GameWorld w = new GameWorld(); w.loadLevel(level);
        for (int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for (int i=0;i<w.propCount;i++) w.propActive[i]=false;
        for (int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
        int crossX=-dy*offset<<16, crossZ=dx*offset<<16;
        int lowX=c(x-dx)+crossX, lowZ=c(y-dy)+crossZ;
        int highX=c(x+dx)+crossX, highZ=c(y+dy)+crossZ;
        SectorData door=w.getSectorDataAtPoint(c(x),c(y));
        require(GameWorld.isDoorSector(door), "wide door missing");
        w.playerBody.x=lowX; w.playerBody.z=lowZ; w.playerBody.rotation=0;
        if (key >= 0) {
            for (int i=0;i<35;i++) { w.movePlayer(dy*(3<<16),dx*(3<<16),0); w.updateTick(); }
            require(door.ceilingHeight==door.floorHeight, "wide edge bypassed locked door");
            require(w.applyItemPickup(key), "wide gate key missing");
        }
        for (int i=0;i<160 && (Math.abs(w.playerBody.x-highX)>(3<<16) || Math.abs(w.playerBody.z-highZ)>(3<<16));i++) {
            w.movePlayer(dy*(3<<16),dx*(3<<16),0); w.updateTick();
        }
        require(Math.abs(w.playerBody.x-highX)<=(3<<16) && Math.abs(w.playerBody.z-highZ)<=(3<<16), "wide door edge blocked level="+level+" offset="+offset);
        require(door.ceilingHeight==door.openCeilingHeight, "edge approach did not open gate");
        for (int i=0;i<160 && (Math.abs(w.playerBody.x-lowX)>(3<<16) || Math.abs(w.playerBody.z-lowZ)>(3<<16));i++) {
            w.movePlayer(-dy*(3<<16),-dx*(3<<16),0); w.updateTick();
        }
        require(Math.abs(w.playerBody.x-lowX)<=(3<<16) && Math.abs(w.playerBody.z-lowZ)<=(3<<16), "wide door edge blocked on return");
        // Approach the closed gate from the opposite side as well.
        door.ceilingHeight=door.floorHeight;
        w.playerBody.x=highX; w.playerBody.z=highZ;
        for (int i=0;i<160 && (Math.abs(w.playerBody.x-lowX)>(3<<16) || Math.abs(w.playerBody.z-lowZ)>(3<<16));i++) {
            w.movePlayer(-dy*(3<<16),-dx*(3<<16),0); w.updateTick();
        }
        require(Math.abs(w.playerBody.x-lowX)<=(3<<16) && Math.abs(w.playerBody.z-lowZ)<=(3<<16), "wide gate did not open from opposite edge");
    }
    private static void lockedDoorAt(int level, int doorType, int key) {
        GameWorld w = new GameWorld(); w.loadLevel(level);
        SectorData target=null;
        for (SectorData sector : w.sectors) {
            if (sector.getSectorType()==doorType) { target=sector; break; }
        }
        require(target!=null,"no matching door type " + doorType + " on level " + level);
        int tag=target.getSectorTag(), x=(tag>>8)&255, y=tag&255;
        if (level==2) {
            for (int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
            require(target.ceilingHeight==target.floorHeight,"M03 green gate must start closed");
            w.playerBody.x=c(x); w.playerBody.z=c(y);
            int wrong=key==GameWorld.ITEM_KEY_GREEN?GameWorld.ITEM_KEY_RED:GameWorld.ITEM_KEY_GREEN;
            w.applyItemPickup(wrong);
            for(int i=0;i<20;i++)w.updateTick();
            require(target.ceilingHeight==target.floorHeight,"wrong card opened M03 gate");
            w.applyItemPickup(key);
            for(int i=0;i<20;i++)w.updateTick();
            require(target.ceilingHeight==target.openCeilingHeight,"green card did not open M03 gate");
            w.loadLevel(level);
            require(!w.hasGreenKey && w.getSectorDataAtPoint(c(x),c(y)).ceilingHeight==0,"M03 gate/key did not reset");
            return;
        }
        if (w.getSectorDataAtPoint(c(x-1),c(y))!=null && w.getSectorDataAtPoint(c(x+1),c(y))!=null) {
            lockedDoor(level,1,0,x-1,y,key);
        } else if (w.getSectorDataAtPoint(c(x),c(y-1))!=null && w.getSectorDataAtPoint(c(x),c(y+1))!=null) {
            lockedDoor(level,0,1,x,y-1,key);
        } else {
            throw new AssertionError("door has no traversable opposite sides on level " + level);
        }
    }

    public static void main(String[] args) throws Exception {
        wideEdge(8,18,16,0,1,18,GameWorld.ITEM_KEY_GOLD);
        wideEdge(8,18,16,0,1,-18,GameWorld.ITEM_KEY_GOLD);
        wideEdge(11,11,12,0,1,42,-1);
        wideEdge(11,11,12,0,1,-42,-1);
        lockedDoor(0,1,0,15,10,GameWorld.ITEM_KEY_GREEN);
        lockedDoor(1,1,0,10,12,GameWorld.ITEM_KEY_GREEN);
        lockedDoor(1,1,0,21,14,GameWorld.ITEM_KEY_RED);
        lockedDoorAt(2,101,GameWorld.ITEM_KEY_GREEN);
        // The city gate is a real gold door after a level-floor covered passage.
        GameWorld city = new GameWorld(); city.loadLevel(8);
        for (int i=0;i<city.monCount;i++) city.monState[i]=GameWorld.MSTATE_INACTIVE;
        SectorData gate=city.getSectorDataAtPoint(c(18),c(16));
        require(GameWorld.isDoorSector(gate) && gate.ceilingHeight==gate.floorHeight, "city gate missing/initially open");
        city.playerBody.x=c(18); city.playerBody.z=c(16)+(60<<16);
        for (int i=0;i<32;i++) city.updateTick();
        require(gate.ceilingHeight==gate.floorHeight, "city gate opened without gold key");
        city.applyItemPickup(GameWorld.ITEM_KEY_GREEN);
        for (int i=0;i<20;i++) city.updateTick();
        require(gate.ceilingHeight==gate.floorHeight, "city gate opened with green card");
        city.applyItemPickup(GameWorld.ITEM_KEY_GOLD);
        for (int i=0;i<20;i++) city.updateTick();
        require(gate.ceilingHeight==gate.openCeilingHeight, "city gate did not open with gold key");
        city.loadLevel(8);
        require(!city.hasGoldKey && city.getSectorDataAtPoint(c(18),c(16)).ceilingHeight==0, "city gate/key did not reset");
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
