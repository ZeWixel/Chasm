package chasm;

/** Real, narrow floor sectors, locked gates, and bidirectional movement. */
public final class StairFlightTest {
    private static void require(boolean b,String message) { if(!b) throw new AssertionError(message); }
    private static int cell(int n) {return ((n-7)*96+48)<<16;}
    private static void test(int level,int x,int z,int dx,int dz,int key) {
        GameWorld w=new GameWorld(); w.loadLevel(level-1);
        for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.propCount;i++) w.propActive[i]=false;
        for(int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
        String where=" level="+level+" door="+x+","+z;
        int[] offsets={-36,-12,12,36}, heights={6,12,12,18};
        SectorData door=null;
        for(int i=0;i<4;i++) {
            SectorData s=w.getSectorDataAtPoint(cell(x)+(dx*offsets[i]<<16),cell(z)+(dz*offsets[i]<<16));
            require(s!=null && s.floorHeight==heights[i],"missing floor tread "+i+where);
            require(GameWorld.isDoorSector(s)==(i==1 || i==2),"wrong gate sector "+i+where);
            if(i==1) door=s;
            if(i==2) require(s==door,"door split into multiple gates"+where);
        }
        int lowX=cell(x-dx),lowZ=cell(z-dz),highX=cell(x+dx),highZ=cell(z+dz);
        require(w.getSectorDataAtPoint(lowX,lowZ).floorHeight==0 && w.getSectorDataAtPoint(highX,highZ).floorHeight==24,"landings"+where);
        if(key>=0) {
            w.playerBody.x=lowX;w.playerBody.z=lowZ;w.playerBody.rotation=0;
            for(int i=0;i<50;i++) {w.movePlayer(dz*(3<<16),dx*(3<<16),0);w.updateTick();}
            require(door.ceilingHeight==door.floorHeight,"locked gate opened"+where);
            require(!w.hasLineOfSight(lowX,lowZ,highX,highZ),"locked gate admits shots"+where);
            require(w.applyItemPickup(key),"key missing"+where);
        } else {w.playerBody.x=lowX;w.playerBody.z=lowZ;w.playerBody.rotation=0;}
        for(int i=0;i<130 && ((highX-w.playerBody.x)*dx+(highZ-w.playerBody.z)*dz)>(3<<16);i++) {
            w.movePlayer(dz*(3<<16),dx*(3<<16),0); w.updateTick();
            require(w.jumpOffset==0 && w.jumpVel==0,"ascending needed a jump"+where);
        }
        require(Math.abs(w.playerBody.x-highX)<=(3<<16) && Math.abs(w.playerBody.z-highZ)<=(3<<16),"could not climb"+where);
        require(door.ceilingHeight==door.openCeilingHeight,"gate did not finish opening"+where);
        for(int i=0;i<130 && ((w.playerBody.x-lowX)*dx+(w.playerBody.z-lowZ)*dz)>(3<<16);i++) {
            w.movePlayer(-dz*(3<<16),-dx*(3<<16),0);w.updateTick();
        }
        require(Math.abs(w.playerBody.x-lowX)<=(3<<16) && Math.abs(w.playerBody.z-lowZ)<=(3<<16),"could not descend"+where);
    }
    private static void upperRoom(int level,int x,int stairY) {
        GameWorld w=new GameWorld();w.loadLevel(level-1);w.playerBody.rotation=0;
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        int low=cell(stairY+1),high=cell(stairY-1),px=cell(x);
        w.playerBody.x=px;w.playerBody.z=low;
        require(w.getSectorDataAtPoint(px,low).floorHeight==24 && w.getSectorDataAtPoint(px,high).floorHeight==48,"upper landings missing level "+level);
        int[] offsets={36,12,-12,-36}, heights={30,36,36,42};
        for(int i=0;i<4;i++) require(w.getSectorDataAtPoint(px,cell(stairY)+(offsets[i]<<16)).floorHeight==heights[i],"upper staircase tread "+i+" level "+level);
        for(int i=0;i<100 && w.playerBody.z>high;i++) {
            w.movePlayer(-(3<<16),0,0);w.updateTick();
            require(w.jumpOffset==0 && w.jumpVel==0,"upper staircase required jump level "+level);
        }
        require(Math.abs(w.playerBody.z-high)<=(3<<16),"cannot climb to upper room level "+level);
        for(int i=0;i<100 && w.playerBody.z<low;i++){w.movePlayer(3<<16,0,0);w.updateTick();}
        require(Math.abs(w.playerBody.z-low)<=(3<<16),"cannot descend from upper room level "+level);
    }
    public static void main(String[] args) {
        upperRoom(12,11,4);upperRoom(14,4,3);upperRoom(15,25,3);upperRoom(16,11,3);
        test(3,10,9,-1,0,GameWorld.ITEM_KEY_GREEN);
        test(4,14,13,-1,0,GameWorld.ITEM_KEY_GREEN);
        test(7,9,10,0,1,-1);
        test(7,13,10,0,1,-1);
        test(7,15,14,-1,0,GameWorld.ITEM_KEY_GOLD);
        test(8,9,13,-1,0,GameWorld.ITEM_KEY_GOLD);
        System.out.println("Six real floor flights: four risers, door locks, ascent/descent OK");
    }
}
