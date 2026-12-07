package chasm;

import java.util.Arrays;

/** Textured tree props are visible in both raster sizes and preserve global shading. */
public final class TreeRenderingTest {
    private static void require(boolean ok, String s) { if (!ok) throw new AssertionError(s); }
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static int[] render(GameWorld w) { int[] p=new int[PortalRenderer.SCREEN_BUFFER_SIZE]; w.render3DView(p); return p; }
    private static int changes(int[] a,int[] b) { int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n; }
    private static void check(GameWorld w,int level,int id,int x,int z,int tx,int tz) {
        w.loadLevel(level-1);
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        int chosen=-1;
        for(int i=0;i<w.propCount;i++) {
            boolean hit=w.propModelId[i]==id && Math.abs(w.propX[i]-c(tx))<(40<<16) && Math.abs(w.propZ[i]-c(tz))<(40<<16);
            w.propActive[i]=hit;if(hit)chosen=i;
        }
        require(chosen>=0,"tree prop absent");
        w.playerBody.x=c(x);w.playerBody.z=c(z);
        w.playerBody.rotation=MathUtils.fastAtan2(w.propX[chosen]-w.playerBody.x,w.propZ[chosen]-w.playerBody.z);
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            w.polyRenderer.shadingMode=PolyRenderer3D.SHADE_VERTEX_PAINT;
            int[] with=render(w);
            require(w.polyRenderer.shadingMode==PolyRenderer3D.SHADE_VERTEX_PAINT,"tree changed global shading mode");
            w.polyRenderer.shadingMode=PolyRenderer3D.SHADE_TEXTURE;
            int[] textured=render(w);
            require(Arrays.equals(with,textured),"tree not textured in default shading mode");
            w.propActive[chosen]=false;int[] without=render(w);w.propActive[chosen]=true;
            require(changes(with,without)>15,"tree not visible level="+level+" fast="+fast);
        }
    }
    public static void main(String[] args) {
        GameWorld w=new GameWorld();
        Model3D tree=w.polyRenderer.getModel(43), palm=w.polyRenderer.getModel(45);
        require(tree!=null && tree.texData!=null && tree.texH==128,"temperate texture absent");
        require(palm!=null && palm.texData!=null && palm.vCount==78 && palm.texH==230,"original palm absent");
        check(w,5,GameWorld.PALM_MODEL,4,4,3,4);
        check(w,9,GameWorld.TREE_MODEL,10,11,9,10);
        PortalRenderer.setFastResolution(false);
        System.out.println("Original palm and authored textured tree render in both resolutions; shading restored");
    }
}
