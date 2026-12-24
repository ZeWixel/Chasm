package chasm;

import java.util.Arrays;

/** Flat ceilings have no artificial rim; no isolated courtyard roof tiles. */
public final class RoofStructureTest {
    private static int c(int n) {return ((n-7)*96+48)<<16;}
    private static void require(boolean b, String msg) {if(!b) throw new AssertionError(msg);}
    private static boolean sky(SectorData s) {return (s.floorTextureId & 255)==51;}
    private static int[] render(GameWorld w) {
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE]; w.render3DView(out); return out;
    }
    private static void checkStructure() {
        int edges=0; GameWorld w=new GameWorld();
        for(int level=0;level<GameWorld.NUM_LEVELS;level++) {
            w.loadLevel(level);
            for(int i=0;i<w.sectors.length;i++) {
                SectorData s=w.sectors[i];
                require(s.openCeilingHeight==128, "wrong roof height level " +(level+1));
                if(GameWorld.isDoorSector(s)) require(s.ceilingHeight==s.floorHeight, "door not closed at start");
                else require(s.ceilingHeight==s.openCeilingHeight, "ceiling changed at load");
            }
            for(int i=0;i<w.wallDefinitions.length;i++) {
                WallDefinition wall=w.wallDefinitions[i];
                if(wall.backSurface==null) continue;
                SectorData a=wall.frontSurface.linkedSector,b=wall.backSurface.linkedSector;
                if(sky(a)==sky(b)) continue;
                SectorData outdoor=sky(a)?a:b, roof=sky(a)?b:a;
                require(outdoor.openCeilingHeight==roof.openCeilingHeight, "artificial ceiling thickness");
                edges++;
            }
            if(level==0) require(sky(w.getSectorDataAtPoint(c(1),c(14))), "mission 1 outdoor spawn covered");
            if(level==1) require(sky(w.getSectorDataAtPoint(c(3),c(13))), "mission 2 outdoor spawn covered");
            if(level==12) {
                for(int y=4;y<=9;y++) for(int x=22;x<=27;x++)
                    require(sky(w.getSectorDataAtPoint(c(x),c(y))), "floating roof in mission 13 rift yard "+x+","+y);
            }
            if(level==9) {
                require(sky(w.getSectorDataAtPoint(c(3),c(14))), "mission 10 outdoor spawn covered");
                require(sky(w.getSectorDataAtPoint(c(5),c(11))), "mission 10 floating roof at courtyard entrance");
            }
            if(level==8) {
                require(sky(w.getSectorDataAtPoint(c(14),c(17))), "city street beyond the gold gate was roofed");
                require(sky(w.getSectorDataAtPoint(c(19),c(18))), "southeast city lane was roofed");
                require(sky(w.getSectorDataAtPoint(c(19),c(20))), "exit courtyard was roofed");
            }
        }
        require(edges>0, "no outdoor roof edges tested");
    }
    private static void checkClosedCourtyard() throws Exception {
        int cases=0;
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            GameWorld w=new GameWorld();w.loadLevel(8);
            for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
            for(int i=0;i<w.propCount;i++) w.propActive[i]=false;
            for(int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
            Sprite alternate=CustomMaterialSet.load("/textures/campaign/medieval.c3m").getFlatTexture(3);
            for(int y=17;y<=20;y++) for(int x=5;x<=20;x++) for(int angle=0;angle<8;angle++) {
                SectorData cameraSector=w.getSectorDataAtPoint(c(x),c(y));
                if(cameraSector==null || !sky(cameraSector)) continue;
                w.playerBody.x=c(x);w.playerBody.z=c(y);w.playerBody.rotation=angle*(MathUtils.QUARTER_CIRCLE/2);
                int[] original=render(w);
                Sprite[] ceilings=new Sprite[w.sectors.length],floors=new Sprite[w.sectors.length];
                for(int i=0;i<w.sectors.length;i++) {
                    SectorData s=w.sectors[i]; ceilings[i]=s.floorTexture; floors[i]=s.ceilingTexture;
                    if(!sky(s)) s.floorTexture=s.ceilingTexture;
                }
                int[] changedCeiling=render(w);
                for(int i=0;i<w.sectors.length;i++) {
                    SectorData s=w.sectors[i]; s.floorTexture=ceilings[i];
                    if(!sky(s)) s.ceilingTexture=alternate;
                }
                int[] changedFloor=render(w);
                for(int i=0;i<w.sectors.length;i++) w.sectors[i].ceilingTexture=floors[i];
                String location=" x="+x+" y="+y+" angle="+angle+" fast="+fast;
                require(Arrays.equals(original,changedCeiling), "covered ceiling visible through closed gate"+location);
                require(Arrays.equals(original,changedFloor), "covered floor visible through closed gate"+location);
                cases++;
            }
        }
        PortalRenderer.setFastResolution(false);
        System.out.println("No indoor floor/ceiling leaks in "+cases+" closed courtyard views");
    }
    private static void checkOpenDoorFrame(int x, int y, int angle, int doorX, int doorY) {
        for(int fast=0;fast<2;fast++) {
            PortalRenderer.setFastResolution(fast!=0);
            GameWorld w=new GameWorld(); w.loadLevel(8);
            for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
            for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
            for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
            w.playerBody.x=c(x); w.playerBody.z=c(y); w.playerBody.rotation=angle;
            SectorData door=w.getSectorDataAtPoint(c(doorX),c(doorY));
            require(GameWorld.isDoorSector(door), "door frame missing");
            int interiorChanges=0;
            for(int h=0;h<=128;h+=64) {
                door.ceilingHeight=(short)h;
                int[] before=render(w); Sprite[] saved=new Sprite[w.sectors.length];
                for(int i=0;i<w.sectors.length;i++) {
                    SectorData sec=w.sectors[i]; saved[i]=sec.floorTexture;
                    if(!sky(sec)) sec.floorTexture=sec.ceilingTexture;
                }
                int[] after=render(w);
                for(int i=0;i<w.sectors.length;i++) w.sectors[i].floorTexture=saved[i];
                int width=PortalRenderer.VIEWPORT_WIDTH, skyRows=PortalRenderer.VIEWPORT_HEIGHT/5;
                // This urban skyline is not a sky-only screen band; SkyDoorTest
                // checks leakage against a true outdoor door view instead.
                if(h==128) for(int py=skyRows;py<PortalRenderer.HALF_VIEWPORT_HEIGHT;py++) for(int px=0;px<width;px++)
                    if(before[py*width+px]!=after[py*width+px])interiorChanges++;
            }
            require(interiorChanges>20, "doorway ceiling not visible");
        }
        PortalRenderer.setFastResolution(false);
    }
    public static void main(String[] args) throws Exception {
        checkStructure(); checkClosedCourtyard();
        checkOpenDoorFrame(18,17,MathUtils.HALF_CIRCLE,18,16);
        checkOpenDoorFrame(6,9,MathUtils.HALF_CIRCLE,6,8);
        System.out.println("Open city and temple frames keep ceilings inside supported openings");
    }
}
