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
        Texture sky=CustomMaterialSet.load("/textures/custom/campaign/medieval.c3m").getSkyTexture();
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            for(int y=10;y<=15;y+=5) {
                camera(w,9,y,7,y);
                int[] with=render(w);w.roofRenderer.enabled=false;
                int[] without=render(w);
                require(changes(with,without)>30,"roof not visible from the street");
                PortalRenderer.setSkyboxTexture(null);
                int[] otherSky=render(w);
                PortalRenderer.setSkyboxTexture(sky);
                for(int i=0;i<with.length;i++) if(with[i]!=without[i])
                    require(without[i]!=otherSky[i],"roof painted over wall, floor, ceiling or door");
                w.roofRenderer.enabled=true;
            }
            // Door panels can be closed, part-way up or fully open. Roof
            // pixels may be visible beyond the opening, but never replace an
            // indoor ceiling, wall, or door panel.
            SectorData door=w.getSectorDataAtPoint(c(7),c(14));
            require(GameWorld.isDoorSector(door),"house door missing");
            for(int height=0;height<=128;height+=64) {
                door.ceilingHeight=(short)height;
                for(int view=0;view<2;view++) {
                    camera(w,view==0?9:6,14,view==0?7:8,14);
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
                w.playerBody.x=c(4);w.playerBody.z=c(house==0?8:15);
                w.playerBody.rotation=angle*(MathUtils.QUARTER_CIRCLE/2);
                int[] with=render(w);w.roofRenderer.enabled=false;int[] without=render(w);
                w.roofRenderer.enabled=true;
                require(Arrays.equals(with,without),"roof leaks through closed house ceiling or wall");
            }
            // Camera close to or under the eave exercises near-plane clipping.
            camera(w,8,10,7,10);
            int[] close=render(w); w.roofRenderer.enabled=false; int[] closeNo=render(w); w.roofRenderer.enabled=true;
            require(changes(close,closeNo)<PortalRenderer.SCREEN_BUFFER_SIZE/2,"near roof smeared across frame");
        }
        // Test every roof separately, so a visible neighbour cannot mask a
        // missing roof sidecar, wrong location, or completely hidden mesh.
        int[][] cases={{9,0,9,10,7,10},{9,1,9,13,7,13},{9,2,13,6,13,3},
                       {10,0,4,13,4,9},{10,1,13,11,13,8},{10,2,3,12,4,13}};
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
                require(changes(with,without)>(fast!=0 && j==5 ? 2 : 15),"roof "+p[1]+" not visible in level "+p[0]+" fast="+fast);
            }
        }
        PortalRenderer.setFastResolution(false);
        w.loadLevel(7);require(w.roofRenderer==null,"roof persisted into another level");
        System.out.println("All six low roofs visible separately; sky clipping, interiors, doors and both resolutions OK");
    }
}
