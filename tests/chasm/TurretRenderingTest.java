package chasm;

import java.util.Arrays;

/** The original turret head and stationary pedestal render in both resolutions. */
public final class TurretRenderingTest {
    static void check(boolean b,String s) {if(!b)throw new AssertionError(s);}
    static int c(int n) {return ((n-7)*96+48)<<16;}
    static int[] render(GameWorld w) {int[] p=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(p);return p;}
    public static void main(String[] args) {
        GameWorld w=new GameWorld();w.loadLevel(2);
        int turret=-1;
        for(int i=0;i<w.monCount;i++) {
            if(w.monType[i]==3 && turret<0)turret=i;else w.monState[i]=GameWorld.MSTATE_INACTIVE;
        }
        check(turret>=0,"turret absent");
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
        w.playerBody.x=c(12);w.playerBody.z=c(9);w.playerBody.rotation=MathUtils.HALF_CIRCLE;
        w.monAngle[turret]=0;w.monFrameA[turret]=w.monFrameB[turret]=0;w.monInterp[turret]=0;
        Model3D head=w.polyRenderer.getModel(3),stand=TurretStand.model();
        check(head!=null && head.vCount==54 && head.texData!=null,"original turret head missing");
        check(stand.texData!=null && stand.frameVerts[0][2]==0 && stand.frameVerts[0][14]==32,"pedestal not grounded");
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            w.polyRenderer.shadingMode=PolyRenderer3D.SHADE_VERTEX_PAINT;int[] on=render(w);
            check(w.polyRenderer.shadingMode==PolyRenderer3D.SHADE_VERTEX_PAINT,"turret leaked shading mode");
            w.polyRenderer.shadingMode=PolyRenderer3D.SHADE_TEXTURE;int[] textured=render(w);
            check(Arrays.equals(on,textured),"turret texture not enabled by default");
            w.monState[turret]=GameWorld.MSTATE_INACTIVE;int[] off=render(w);w.monState[turret]=GameWorld.MSTATE_IDLE;
            int changed=0,minY=999,maxY=0;
            for(int i=0;i<on.length;i++) if(on[i]!=off[i]) {changed++;int y=i/PortalRenderer.VIEWPORT_WIDTH;minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
            check(changed>100 && maxY-minY>(fast!=0?12:25),"head and pedestal not visible: "+changed+" height="+(maxY-minY)+" fast="+fast);
        }
        PortalRenderer.setFastResolution(false);
        System.out.println("Original textured turret head and grounded pedestal visible in both resolutions");
    }
}
