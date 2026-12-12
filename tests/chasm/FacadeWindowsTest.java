package chasm;

import java.util.Arrays;

/** Shutters are street-facing opaque wall art, never openings or props. */
public final class FacadeWindowsTest {
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static void require(boolean b,String msg) { if(!b) throw new AssertionError(msg); }
    private static int[] render(GameWorld w) {
        Arrays.fill(PortalRenderer.screenBuffer,0x12345678);
        w.render3DView(PortalRenderer.screenBuffer);
        return (int[])PortalRenderer.screenBuffer.clone();
    }
    private static int changes(int[] a, int[] b) {
        int n=0; for(int i=0;i<a.length;i++) if(a[i]!=b[i]) n++; return n;
    }
    public static void main(String[] args) throws Exception {
        GameWorld w=new GameWorld(); w.loadLevel(8);
        Texture window=LevelLoader.getTexture((byte)23), normal=LevelLoader.getTexture((byte)1);
        require(window.width==128 && window.height==128 && window.pixelData!=normal.pixelData,"window texture missing");
        int count=0;
        for(int i=0;i<w.wallDefinitions.length;i++) {
            WallDefinition wall=w.wallDefinitions[i];
            if((wall.frontSurface.mainTextureId&255)!=23) continue;
            Point2D a=w.vertices[wall.startVertexId&65535], b=w.vertices[wall.endVertexId&65535];
            require(wall.isSolid() && wall.isCollidable() && wall.backSurface==null && !wall.isDoor(),"window became an opening");
            require((a.x>>16)==96 && (b.x>>16)==96 && Math.abs(a.y-b.y)==(96<<16),"window wall size or location");
            require((wall.frontSurface.textureOffsetX&65535)==0,"window texture phase"); count++;
        }
        require(count==2,"expected two facade windows, got "+count);
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            for(int y=10;y<=15;y+=5) {
                w.playerBody.x=c(10); w.playerBody.z=c(y); w.playerBody.rotation=MathUtils.THREE_QUARTER_CIRCLE;
                int[] with=render(w); LevelLoader.registerExternalTexture((byte)23,normal);
                int[] without=render(w); LevelLoader.registerExternalTexture((byte)23,window);
                require(changes(with,without)>40,"shutter not visible from street");
            }
            // The shutters must not be drawn through the solid house wall or
            // through the closed gate into the separate eastern courtyard.
            for(int pass=0;pass<2;pass++) for(int angle=0;angle<8;angle++) {
                w.playerBody.x=c(pass==0?4:19); w.playerBody.z=c(pass==0?10:12);
                w.playerBody.rotation=angle*(MathUtils.QUARTER_CIRCLE/2);
                int[] with=render(w); LevelLoader.registerExternalTexture((byte)23,normal);
                int[] without=render(w); LevelLoader.registerExternalTexture((byte)23,window);
                require(Arrays.equals(with,without),"shutters visible through house wall/closed gate");
            }
        }
        PortalRenderer.setFastResolution(false);
        System.out.println("City shutters: solid wall panels, outdoor visibility and occlusion in both resolutions OK");
    }
}
