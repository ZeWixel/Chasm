package chasm;

import java.util.Arrays;

/** Level-floor outdoor entrances with visible overhead lintels and working doors. */
public final class CoveredPassageTest {
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static void require(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    private static int[] render(GameWorld w) {
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        Arrays.fill(out, 0x12345678); w.render3DView(out); return out;
    }
    private static void walkTo(GameWorld w, int target) {
        for (int i=0;i<180 && Math.abs(w.playerBody.x-target)>(1<<16);i++) {
            int delta=target-w.playerBody.x;
            int step=6<<16;
            int move=delta>step?step:delta< -step? -step:delta;
            w.movePlayer(0,move,0); w.updateTick();
            require(w.jumpOffset==0 && w.jumpVel==0, "passage required a jump");
        }
        require(Math.abs(w.playerBody.x-target)<(1<<16), "could not traverse passage");
    }
    private static void passage(int level, int outside, int inside, int lastInside, int doorX) {
        GameWorld w=new GameWorld(); w.loadLevel(level);
        for (int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for (int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
        for (int i=0;i<w.propCount;i++) w.propActive[i]=false;
        SectorData yard=w.getSectorDataAtPoint(c(outside),c(12));
        SectorData hall=w.getSectorDataAtPoint(c(inside),c(12));
        SectorData end=w.getSectorDataAtPoint(c(lastInside),c(12));
        SectorData door=w.getSectorDataAtPoint(c(doorX),c(12));
        require(yard.floorHeight==0 && hall.floorHeight==0 && end.floorHeight==0 && door.floorHeight==0, "raised entrance in mission " +(level+1));
        require((yard.floorTextureId & 255)==51 && yard.ceilingHeight==152, "missing sky");
        require(hall.ceilingHeight==128 && end.ceilingHeight==128 && (hall.floorTextureId & 255)!=51, "missing overhead lintel");
        require(GameWorld.isDoorSector(door) && door.ceilingHeight==0, "locked door missing");
        w.playerBody.x=c(outside); w.playerBody.z=c(12); w.playerBody.rotation=MathUtils.QUARTER_CIRCLE;
        int[] withLintel=render(w);
        hall.ceilingHeight=152;
        int[] withoutLintel=render(w);
        hall.ceilingHeight=128;
        int upperChanges=0;
        for(int y=0;y<PortalRenderer.HALF_VIEWPORT_HEIGHT;y++) for(int x=0;x<PortalRenderer.VIEWPORT_WIDTH;x++)
            if(withLintel[y*PortalRenderer.VIEWPORT_WIDTH+x]!=withoutLintel[y*PortalRenderer.VIEWPORT_WIDTH+x]) upperChanges++;
        require(upperChanges>20, "overhead lintel did not render");
        // Indoor ceilings must not paint over the sky while the gate animates.
        w.playerBody.x=c(outside-1);
        int ceilingChanges=0;
        for (int h=0;h<=128;h+=64) {
            door.ceilingHeight=(short)h;
            int[] before=render(w);
            Sprite[] saved=new Sprite[w.sectors.length];
            for(int i=0;i<w.sectors.length;i++) {
                SectorData sec=w.sectors[i]; saved[i]=sec.floorTexture;
                if(sec.floorTexture!=null && sec.ceilingTexture!=null) sec.floorTexture=sec.ceilingTexture;
            }
            int[] after=render(w);
            for(int i=0;i<w.sectors.length;i++) w.sectors[i].floorTexture=saved[i];
            int width=PortalRenderer.VIEWPORT_WIDTH, skyRows=PortalRenderer.VIEWPORT_HEIGHT/14;
            for(int y=0;y<skyRows;y++) for(int x=width/3;x<width*2/3;x++)
                require(before[y*width+x]==after[y*width+x], "ceiling leaked into sky");
            for(int y=skyRows;y<PortalRenderer.HALF_VIEWPORT_HEIGHT;y++) for(int x=width/3;x<width*2/3;x++)
                if(before[y*width+x]!=after[y*width+x]) ceilingChanges++;
        }
        require(ceilingChanges>20, "indoor ceiling not rendered");
        door.ceilingHeight=0; w.playerBody.x=c(outside);
        w.playerBody.rotation=0;
        for(int i=0;i<16;i++) {w.movePlayer(0,6<<16,0);w.updateTick();}
        require(Math.abs(w.playerBody.x-c(inside)) < (1<<16) && w.jumpOffset==0, "cannot walk onto covered passage");
        for(int i=0;i<16;i++) {w.movePlayer(0,-(6<<16),0);w.updateTick();}
        require(Math.abs(w.playerBody.x-c(outside)) < (1<<16) && w.jumpOffset==0, "cannot walk back outside");
        require(door.ceilingHeight==0 && !w.hasGoldKey, "gold door opened without key");
        walkTo(w,c(lastInside));
        for(int i=0;i<25;i++) {w.movePlayer(0,6<<16,0);w.updateTick();}
        require(w.playerBody.x < c(doorX) && door.ceilingHeight==0, "locked gate was bypassed");
        require(w.applyItemPickup(GameWorld.ITEM_KEY_GOLD), "could not obtain gold key");
        walkTo(w,c(doorX+1));
        require(door.ceilingHeight==door.openCeilingHeight, "gold gate did not open");
        walkTo(w,c(outside));
    }
    public static void main(String[] args) {
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            passage(4,8,9,11,12);
            passage(8,14,15,16,17);
        }
        PortalRenderer.setFastResolution(false);
        System.out.println("Covered entrances: flat floors, lintels, sky, locked gates and walk-through in both resolutions OK");
    }
}
