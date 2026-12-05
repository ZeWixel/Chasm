package chasm;

/** Check actual authored lava sectors, floor contact, safe bridge and reset. */
public final class LavaTest {
    static int c(int n) { return ((n-7)*96+48)<<16; }
    static void check(boolean b,String msg) { if(!b) throw new AssertionError(msg); }
    public static void main(String[] args) {
        GameWorld w=new GameWorld(); w.loadLevel(6);
        for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        w.playerBody.x=c(8); w.playerBody.z=c(12);
        SectorData lava=w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z);
        check(lava!=null && lava.getSectorType()==104,"lava sector missing");
        check(lava.ceilingTexture!=null,"lava floor material missing");
        w.health=100; w.armor=0; w.levelTick=0; w.jumpOffset=0;
        for(int i=0;i<16;i++) w.updateTick();
        check(w.health==84,"lava contact should damage on ticks 8 and 16, hp="+w.health);
        w.health=100; w.levelTick=0; w.triggerJump();
        for(int i=0;i<16;i++) w.updateTick();
        check(w.health==100,"lava damaged airborne player");
        // Falling off a bridge is dangerous, but the player can jump back out.
        w.playerBody.x=c(8); w.playerBody.z=c(13); w.playerBody.rotation=0;
        w.jumpOffset=0; w.jumpVel=0; w.triggerJump();
        for(int i=0;i<8;i++) w.updateTick();
        for(int i=0;i<16;i++) { w.movePlayer(0,6<<16,0); w.updateTick(); }
        SectorData escaped=w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z);
        check(escaped!=null && escaped.floorHeight==24,"cannot jump out of lava");
        w.playerBody.x=c(10); w.playerBody.z=c(14); w.jumpOffset=0; w.jumpVel=0;
        check(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z).floorHeight==24,"bridge missing");
        for(int i=0;i<32;i++) w.updateTick();
        check(w.health==100,"bridge should be safe");
        w.playerBody.x=c(8);w.playerBody.z=c(12);w.health=1;
        for(int i=0;i<8;i++) w.updateTick();
        check(w.gameOver,"lava should kill at low health");
        w.loadLevel(5);check(!w.gameOver,"level reset");
        System.out.println("Lava floor, contact damage, jump, safe bridge and death/reset OK");
    }
}
