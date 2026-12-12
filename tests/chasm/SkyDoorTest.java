package chasm;

import java.util.Arrays;

/** Prevent indoor ceiling spans from leaking into the sky above exterior doors. */
public final class SkyDoorTest {
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static void require(boolean b, String message) { if (!b) throw new AssertionError(message); }
    private static int[] render(GameWorld w) {
        Arrays.fill(PortalRenderer.screenBuffer, 0x12345678);
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        w.render3DView(out); return out;
    }
    public static void main(String[] args) {
        int changedBelow=0, cases=0;
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            for (int h=0;h<=128;h+=64) {
                GameWorld w=new GameWorld(); w.loadLevel(0);
                for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
                for(int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
                for(int i=0;i<w.propCount;i++) w.propActive[i]=false;
                w.playerBody.x=c(7); w.playerBody.z=c(12);
                w.playerBody.rotation=MathUtils.HALF_CIRCLE;
                SectorData door=w.getSectorDataAtPoint(c(6),c(10));
                require(GameWorld.isDoorSector(door), "expected exterior door");
                door.ceilingHeight=(short)h;
                Sprite[] saved=new Sprite[w.sectors.length];
                int[] before=render(w);
                for(int i=0;i<w.sectors.length;i++) {
                    SectorData s=w.sectors[i]; saved[i]=s.floorTexture;
                    if(s.floorTexture!=null && s.ceilingTexture!=null) s.floorTexture=s.ceilingTexture;
                }
                int[] swapped=render(w);
                for(int i=0;i<w.sectors.length;i++) w.sectors[i].floorTexture=saved[i];
                int width=PortalRenderer.VIEWPORT_WIDTH;
                // This part of the frame is sky above the doorway in both
                // resolutions. Swapping all indoor ceilings must not affect it.
                int skyRows = fast==0 ? 50 : 25;
                for(int y=0;y<skyRows;y++) for(int x=width/3;x<width*2/3;x++)
                    require(before[y*width+x]==swapped[y*width+x], "indoor ceiling leaked into sky, h="+h+" fast="+fast+" x="+x+" y="+y);
                if(h==128) for(int y=skyRows;y<PortalRenderer.HALF_VIEWPORT_HEIGHT;y++) for(int x=width/3;x<width*2/3;x++)
                    if(before[y*width+x]!=swapped[y*width+x]) changedBelow++;
                cases++;
            }
        }
        require(changedBelow>20, "test did not observe indoor ceiling inside open doorway");
        PortalRenderer.setFastResolution(false);
        System.out.println("Sky/door clipping OK: " + cases + " closed, partial and open door views; indoor ceiling remains visible");
    }
}
