package chasm;

import java.util.Arrays;

/** Door stairs and thematic decorations are present in runtime, not only JSON. */
public final class ArchitectureDetailsTest {
    private static void check(boolean b,String msg) { if(!b) throw new AssertionError(msg); }
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static int[] image(GameWorld w) {
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE]; w.render3DView(out); return out;
    }
    private static void stairs() {
        GameWorld w=new GameWorld(); w.loadLevel(2);
        for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.propCount;i++) w.propActive[i]=false;
        SectorData door=w.getSectorDataAtPoint(c(10),c(9));
        check(GameWorld.isDoorSector(door) && door.floorHeight==12,"door step missing");
        check(w.getSectorDataAtPoint(c(9),c(9)).floorHeight==24,"upper landing missing");
        check(w.getSectorDataAtPoint(c(11),c(9)).floorHeight==0,"lower landing missing");
        w.playerBody.x=c(11); w.playerBody.z=c(9); w.playerBody.rotation=0;
        w.applyItemPickup(GameWorld.ITEM_KEY_GREEN);
        for(int i=0;i<50 && w.playerBody.x>c(9)+(6<<16);i++) {w.movePlayer(0,-(6<<16),0);w.updateTick(); check(w.jumpOffset==0,"step required a jump");}
        check(w.playerBody.x<c(9)+(10<<16),"did not walk across both risers");
    }
    private static void decorations() {
        int trees=0,tables=0;
        GameWorld w=new GameWorld();
        for(int level=8;level<=11;level++) {
            w.loadLevel(level);
            for(int i=0;i<w.propCount;i++) {
                int id=w.propModelId[i];
                check(id!=32,"Egyptian obelisk in medieval mission");
                if(id==GameWorld.TREE_MODEL) {
                    trees++;
                    SectorData s=w.getSectorDataAtPoint(w.propX[i],w.propZ[i]);
                    check(s!=null && (s.floorTextureId&255)==51,"tree not outdoors");
                    check(!w.isBarrel(i) && w.propHalfX[i]>0,"tree was not loaded as solid tree");
                }
                if(id==GameWorld.MEDIEVAL_TABLE_MODEL) {tables++;check(!w.isBarrel(i),"table became a barrel");}
            }
        }
        check(trees>=6 && tables>=6,"missing themed decorations");
        w.loadLevel(8);
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        int tree=-1;
        for(int i=0;i<w.propCount;i++) if(w.propModelId[i]==GameWorld.TREE_MODEL) {tree=i;break;}
        check(tree>=0,"no city tree");
        w.playerBody.x=c(10);w.playerBody.z=c(11);
        w.playerBody.rotation=MathUtils.fastAtan2(w.propX[tree]-w.playerBody.x,w.propZ[tree]-w.playerBody.z);
        int[] with=image(w);w.propActive[tree]=false;int[] without=image(w);
        check(!Arrays.equals(with,without),"tree did not render in the city");
    }
    public static void main(String[] args) {stairs(); decorations(); System.out.println("Door steps and medieval trees/tables verified in runtime");}
}
