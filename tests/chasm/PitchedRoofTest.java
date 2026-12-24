package chasm;
import java.util.Arrays;

/** Real pitched triangles render only where portal geometry admits sky. */
public final class PitchedRoofTest {
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static void require(boolean b,String msg) {if(!b)throw new AssertionError(msg);}
    private static int[] render(GameWorld w) {
        Arrays.fill(PortalRenderer.screenBuffer,0x12345678);
        w.render3DView(PortalRenderer.screenBuffer);
        return (int[])PortalRenderer.screenBuffer.clone();
    }
    private static int changes(int[] a,int[] b) {
        int count=0;for(int i=0;i<a.length;i++) if(a[i]!=b[i]) count++;return count;
    }
    private static void camera(GameWorld w,int x,int z,int tx,int tz) {
        w.playerBody.x=c(x);w.playerBody.z=c(z);
        w.playerBody.rotation=MathUtils.fastAtan2(c(tx)-c(x),c(tz)-c(z));
    }
    public static void main(String[] args) throws Exception {
        GameWorld w=new GameWorld(); w.loadLevel(8);
        require(w.roofRenderer!=null,"missing authored roofs");
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
        Texture sky=CustomMaterialSet.load("/textures/campaign/medieval.c3m").getSkyTexture();
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            camera(w,0,6,1,7);
            int[] roofWith=render(w);w.roofRenderer.enabled=false;
            int[] roofWithout=render(w);
            require(changes(roofWith,roofWithout)>30,"starting-abode roof not visible from the west exterior view");
            PortalRenderer.setSkyboxTexture(null);
            int[] roofOtherSky=render(w);
            PortalRenderer.setSkyboxTexture(sky);
            for(int i=0;i<roofWith.length;i++) if(roofWith[i]!=roofWithout[i])
                require(roofWithout[i]!=roofOtherSky[i],"roof painted over wall, floor, ceiling or door");
            w.roofRenderer.enabled=true;
            // Door panels can be closed, part-way up or fully open. Roof
            // pixels may be visible beyond the opening, but never replace an
            // indoor ceiling, wall, or door panel.
            SectorData door=w.getSectorDataAtPoint(c(6),c(8));
            require(GameWorld.isDoorSector(door),"starting-abode door missing");
            for(int height=0;height<=128;height+=64) {
                door.ceilingHeight=(short)height;
                for(int view=0;view<2;view++) {
                    camera(w,6,view==0?9:7,6,8);
                    int[] with=render(w); w.roofRenderer.enabled=false; int[] without=render(w);
                    PortalRenderer.setSkyboxTexture(null); int[] otherSky=render(w);
                    PortalRenderer.setSkyboxTexture(sky); w.roofRenderer.enabled=true;
                    for(int i=0;i<with.length;i++) if(with[i]!=without[i])
                        require(without[i]!=otherSky[i],"roof leaks over an animating house door or interior");
                }
            }
            door.ceilingHeight=door.floorHeight;
            // A closed house completely hides both roofs from its interior.
            for(int house=0;house<2;house++) for(int angle=0;angle<8;angle++) {
                w.playerBody.x=c(house==0?6:7);w.playerBody.z=c(house==0?7:6);
                w.playerBody.rotation=angle*(MathUtils.QUARTER_CIRCLE/2);
                int[] with=render(w);w.roofRenderer.enabled=false;int[] without=render(w);
                w.roofRenderer.enabled=true;
                require(Arrays.equals(with,without),"roof leaks through closed house ceiling or wall");
            }
            // Camera close to or under the eave exercises near-plane clipping.
            camera(w,4,6,6,6);
            int[] close=render(w); w.roofRenderer.enabled=false; int[] closeNo=render(w); w.roofRenderer.enabled=true;
            require(changes(close,closeNo)<PortalRenderer.SCREEN_BUFFER_SIZE/2,"near roof smeared across frame");
        }
        // Test every roof separately, so a visible neighbour cannot mask a
        // missing roof sidecar, wrong location, or completely hidden mesh.
        int[][] cases={{9,0,0,6,1,7},{9,1,7,12,8,11},{9,2,20,13,19,12},
                       {9,3,7,15,6,14},{9,4,11,14,12,14},
                       {10,0,4,16,4,9},{10,1,13,11,13,8},{10,2,4,14,5,13}};
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            for(int j=0;j<cases.length;j++) {
                int[] p=cases[j]; w.loadLevel(p[0]-1);
                require(w.roofRenderer!=null,"missing level roofs");
                for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
                for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
                for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
                w.roofRenderer.roofFilter=p[1];
                camera(w,p[2],p[3],p[4],p[5]);
                int[] with=render(w);w.roofRenderer.enabled=false;int[] without=render(w);
                require(changes(with,without)>15,"roof "+p[1]+" not visible in level "+p[0]+" fast="+fast);
            }
        }
        PortalRenderer.setFastResolution(false);
        w.loadLevel(7);require(w.roofRenderer==null,"roof persisted into another level");
        System.out.println("All eight M09-M10 roofs visible separately; sky clipping, interiors, doors and both resolutions OK");
    }
}
