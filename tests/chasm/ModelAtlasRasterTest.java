package chasm;
import java.util.Arrays;

/** A compact 32-wide atlas must sample identically to a 64-wide padded atlas. */
public final class ModelAtlasRasterTest {
    static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static int[] affine(byte[] tex, int h, int logicalH, int size, boolean lut){
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE], pal=new int[256];
        for(int i=1;i<255;i++)pal[i]=(i<<16)|((255-i)<<8)|i;
        PolyRenderer3D.fillTriangleTexturedCached(5,5,0,0, 75,5,63,0, 5,5+size,0,logicalH-1,
            tex,h,pal,256,0x11aa22,0,false,out,lut?newLut(pal):null);
        return out;
    }
    static int[] newLut(int[] pal){int[] a=new int[256]; for(int i=0;i<256;i++)a[i]=0xff000000|pal[i];return a;}
    static int[] perspective(byte[] tex, int h, int logicalH, boolean transparent){
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE],pal=new int[256];
        for(int i=1;i<255;i++)pal[i]=(i<<16)|((255-i)<<8)|i;
        PolyRenderer3D.fillPerspectiveTexture(5,5,80,0,0, 75,5,200,63,0, 5,90,120,0,logicalH-1,
            tex,h,pal,256,0,0x11aa22,transparent,false,out);
        return out;
    }
    public static void main(String[] args){
        int h=18;byte[] compact=new byte[32*h], wide=new byte[64*h*2];
        for(int y=0;y<h;y++)for(int x=0;x<32;x++){
            byte v=(byte)((x+y)%7==0?0:(1+(x*7+y*11)%253));
            compact[y*32+x]=v;for(int yy=0;yy<2;yy++){wide[(y*2+yy)*64+2*x]=v;wide[(y*2+yy)*64+2*x+1]=v;}
        }
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            for(int size=12;size<=60;size+=48)for(int lut=0;lut<2;lut++)
                require(Arrays.equals(affine(compact,h,h*2,size,lut!=0),affine(wide,h*2,h*2,size,lut!=0)),"affine atlas addressing");
            for(int trans=0;trans<2;trans++)
                require(Arrays.equals(perspective(compact,h,h*2,trans!=0),perspective(wide,h*2,h*2,trans!=0)),"perspective atlas addressing");
        }
        GameWorld w=new GameWorld();Model3D m=w.polyRenderer.getModel(0);
        require(m.texW==32 && m.texH==456 && m.texData.length==32*456,"large atlas not loaded compactly");
        for(int i=0;i<m.submodels.length;i++)require(m.submodels[i].texData==m.texData && m.submodels[i].texW==32,"limb atlas sharing");
        Model3D palm=w.polyRenderer.getModel(45);
        require(palm.texW==64 && palm.texH==230,"small palm changed");
        PortalRenderer.setFastResolution(false);
        System.out.println("Compact atlas, limb sharing, small atlas, affine and perspective raster OK");
    }
}
