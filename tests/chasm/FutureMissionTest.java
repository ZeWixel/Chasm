package chasm;

/** Walk the real player through both future-era key routes and door sequences. */
public final class FutureMissionTest {
    static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static int c(int n){return ((n-7)*96+48)<<16;}
    static void walk(GameWorld w,int x,int z,boolean jump){
        int tx=c(x),tz=c(z);
        for(int i=0;i<600 && (Math.abs(w.playerBody.x-tx)>1000 || Math.abs(w.playerBody.z-tz)>1000);i++) {
            if(jump && w.jumpOffset==0 && w.jumpVel==0)w.triggerJump();
            int dx=tx-w.playerBody.x,dz=tz-w.playerBody.z,step=6<<16;
            w.movePlayer(Math.max(-step,Math.min(step,dz)),Math.max(-step,Math.min(step,dx)),0);
            w.updateTick();
        }
        require(Math.abs(w.playerBody.x-tx)<=1000 && Math.abs(w.playerBody.z-tz)<=1000,
                "stuck on mission "+(w.currentLevel+1)+" to "+x+","+z+" at "+(w.playerBody.x>>16)+","+(w.playerBody.z>>16));
    }
    static GameWorld setup(int level){
        GameWorld w=new GameWorld();w.loadLevel(level);w.playerBody.rotation=0;
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_DEAD;
        require(!w.hasGreenKey && !w.hasRedKey,"keys leaked into new mission");return w;
    }
    static void locked(GameWorld w,int x,int z){
        SectorData door=w.getSectorDataAtPoint(c(x),c(z));
        require(GameWorld.isDoorSector(door) && door.ceilingHeight==door.floorHeight,"door not initially locked");
    }
    static void tryLocked(GameWorld w,int forward,int strafe,int axis,int boundary,boolean lower){
        for(int i=0;i<35;i++){w.movePlayer(forward,strafe,0);w.updateTick();}
        int pos=axis==0?w.playerBody.x:w.playerBody.z;
        require(lower ? pos<boundary : pos>boundary,"passed a locked key door");
    }
    static void mission13(){
        GameWorld w=setup(12);locked(w,20,16);
        walk(w,3,17,false);walk(w,11,17,false);walk(w,13,17,false);walk(w,19,16,false);
        tryLocked(w,0,6<<16,0,c(20),true);
        walk(w,13,16,false);walk(w,13,10,false);walk(w,13,8,false);walk(w,11,8,false);
        walk(w,10,8,true);walk(w,9,8,false);
        MovingPlatformTest.cross(w,9,8,3,8);walk(w,2,8,false);
        require(w.hasGreenKey,"green card not collected across lava");
        walk(w,3,8,false);MovingPlatformTest.cross(w,3,8,9,8);
        walk(w,10,8,false);walk(w,11,8,false);walk(w,13,8,false);walk(w,13,16,false);
        walk(w,19,16,false);walk(w,21,16,false);walk(w,24,16,false);walk(w,24,10,false);
        walk(w,24,8,false);walk(w,25,6,false);
        w.interactOrNextLevel();require(w.levelCompleted,"mission 13 did not complete");
        w.loadLevel(12);require(!w.hasGreenKey && !w.levelCompleted,"mission 13 did not reset");
    }
    static void mission14(){
        GameWorld w=setup(13);locked(w,15,15);locked(w,18,11);
        walk(w,4,15,false);walk(w,4,12,false);walk(w,4,11,true);
        MovingPlatformTest.cross(w,4,11,4,7);walk(w,4,4,false);walk(w,4,2,false);
        require(w.hasGreenKey && !w.hasRedKey,"first key order wrong");
        walk(w,4,4,false);walk(w,4,7,false);MovingPlatformTest.cross(w,4,7,4,11);
        walk(w,4,12,false);walk(w,4,15,false);walk(w,11,15,false);walk(w,14,15,false);
        walk(w,17,15,false);walk(w,18,12,false);
        tryLocked(w,-(6<<16),0,1,c(11),false);
        walk(w,18,13,false);walk(w,19,13,false);
        require(w.hasRedKey,"red card not collected beyond green door");
        walk(w,18,13,false);walk(w,18,8,false);walk(w,24,8,false);walk(w,25,5,true);
        w.interactOrNextLevel();require(w.levelCompleted,"mission 14 did not complete");
        w.loadLevel(13);require(!w.hasGreenKey && !w.hasRedKey && !w.levelCompleted,"mission 14 did not reset");
    }
    static void mission15(){
        GameWorld w=setup(14);locked(w,15,14);locked(w,19,10);
        walk(w,3,15,false);walk(w,11,15,false);walk(w,11,8,false);walk(w,11,5,true);
        require(w.hasGreenKey && !w.hasRedKey,"mission 15 green key missing");
        walk(w,11,8,false);walk(w,11,14,false);walk(w,17,14,false);walk(w,21,16,false);
        walk(w,23,16,false);walk(w,25,16,false);walk(w,25,13,true);
        MovingPlatformTest.cross(w,25,13,25,9);walk(w,25,4,false);walk(w,25,2,false);
        require(w.hasRedKey,"mission 15 red card missing beyond ferry");
        walk(w,25,4,false);walk(w,25,9,false);MovingPlatformTest.cross(w,25,9,25,13);
        walk(w,25,16,false);walk(w,23,16,false);walk(w,21,16,false);walk(w,19,14,false);
        walk(w,19,9,false);walk(w,20,8,false);walk(w,21,5,true);
        w.interactOrNextLevel();require(w.levelCompleted,"mission 15 did not complete");
    }
    static void mission16(){
        GameWorld w=setup(15);locked(w,18,14);
        walk(w,3,15,false);walk(w,11,15,false);walk(w,11,8,false);walk(w,9,8,false);walk(w,9,7,true);
        MovingPlatformTest.cross(w,9,7,3,7);walk(w,2,7,false);
        require(w.hasGreenKey,"mission 16 card missing");
        walk(w,3,7,false);MovingPlatformTest.cross(w,3,7,9,7);
        walk(w,9,8,false);walk(w,11,8,false);walk(w,11,14,false);walk(w,19,14,false);walk(w,24,15,false);
        w.interactOrNextLevel();require(w.levelCompleted,"mission 16 did not complete");
    }
    public static void main(String[] args){mission13();mission14();mission15();mission16();System.out.println("Future-era key collection, locked doors, jumps, real movement and reset OK");}
}
