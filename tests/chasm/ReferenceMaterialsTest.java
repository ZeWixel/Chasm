package chasm;

/** Actual C3B wall choices, image aspect ratios, alignment, and shared data. */
public final class ReferenceMaterialsTest {
    private static void require(boolean ok,String message) {if(!ok) throw new AssertionError(message);}
    public static void main(String[] args) throws Exception {
        String[] manifests={"egypt","medieval","future"};
        Texture irregular = new Texture((byte)1, 5, 7, 0, 0);
        irregular.setPixelData(0, new byte[7]);
        irregular.setPixelData(2, new byte[7]);
        irregular.setPixelData(4, new byte[7]);
        require(irregular.getPixelRowFast(5) == irregular.getPixelRowFast(0), "non-power-of-two wall width does not wrap");
        require(irregular.getPixelRowFast(-1) == irregular.getPixelRowFast(4), "negative wall column does not wrap");
        for(int i=0;i<manifests.length;i++) {
            CustomMaterialSet set=CustomMaterialSet.load("/textures/campaign/"+manifests[i]+".c3m");
            Texture a=set.getWallTexture(1), b=set.getWallTexture(i==0?5:i==1?3:6);
            require(a!=null && b!=null && a.height==128 && a.width>=64,"lost wall aspect ratio "+manifests[i]);
            require(a!=b && a.pixelData==b.pixelData && a.colorPalettes==b.colorPalettes,"duplicate slots do not share bitmap safely "+manifests[i]);
            byte[][] data=a.pixelData; a.pixelData=null;
            require(b.pixelData==data,"animation target objects not independent"); a.pixelData=data;
        }
        CustomMaterialSet egypt=CustomMaterialSet.load("/textures/campaign/egypt.c3m");
        BMPLoader mural=BMPLoader.loadBMP("/textures/campaign/egypt4.bmp");
        Texture egyptWall=egypt.getWallTexture(4);
        require(egyptWall.width==mural.width && egyptWall.height==mural.height, "Egyptian mural dimensions");
        for(int x=0;x<mural.width;x++) for(int y=0;y<mural.height;y++) {
            int b=egyptWall.pixelData[x>>1][y]&255;
            int pix=(x&1)==0 ? b>>4 : b&15;
            require(pix==(mural.indices[y*mural.width+x]&15),"Egyptian mural bitmap binding");
        }
        GameWorld w=new GameWorld(); int aligned=0;
        for(int level=0;level<16;level++) {
            w.loadLevel(level);
            for(int i=0;i<w.wallDefinitions.length;i++) {
                WallDefinition wall=w.wallDefinitions[i];
                WallSurface surf=wall.frontSurface;
                int tex=surf.mainTextureId & 255;
                if(wall.isDoor() || wall.isMaskedFence() || tex==47 || tex==46 || tex==23) continue;
                Point2D a=w.vertices[wall.startVertexId & 65535],b=w.vertices[wall.endVertexId & 65535];
                int expected=a.x!=b.x ? ((a.x>>16)*(b.x>a.x?1:-1)) & 127
                                        : ((a.y>>16)*(b.y>a.y?1:-1)) & 127;
                require((surf.textureOffsetX & 65535)==expected,"wall texture phase level "+(level+1));
                if(level==0) require(tex==1 || tex==6 || tex==9 || tex==10 || tex==21 || tex==23 || tex==28 || tex==30 || tex==32 || tex==34 || tex==36 || tex==42,"random MAP.01 room panel");
                else if(level==1) require(tex==1 || tex==2 || tex==10 || tex==11 || tex==12
                        || tex==19 || tex==20 || tex==21 || tex==34 || tex==35,"random M02 panel");
                else if(level==2) require(tex==1 || tex==10 || tex==12 || tex==18 || tex==19 || tex==20 || tex==21 || tex==22 || tex==23,"random M03 room/corridor panel");
                else if(level==3) require(tex==1 || tex==10 || tex==12 || tex==18 || tex==19 || tex==20 || tex==21 || tex==22 || tex==23,"random M04 tomb/industrial panel");
                else if(level==4) require(tex>=1 && tex<=4,"random M05 Egyptian mural");
                else if(level==5) require(tex>=1 && tex<=4,"random M06 Egyptian mural");
                else if(level==6 || level==7) require(tex>=1 && tex<=4,"random Egyptian mural");
                else if(level<4) require(tex==1 || tex==10,"random industrial panel");
                else if(level<8) require(tex==1 || tex==4,"random Egyptian mural");
                else if(level<12) require(tex==1 || tex==2 || tex>=20 && tex<=22,"random medieval wall");
                else require(tex==5,"random future wall");
                aligned++;
            }
        }
        require(aligned>500,"too few walls checked");
        System.out.println("Era wall choices, 128-high original textures, shared storage and world alignment OK");
    }
}
