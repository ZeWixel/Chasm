package chasm;

/** Real ferry boarding, riding, jumping off, lava damage and rendering. */
public final class MovingPlatformTest {
    private static int c(int n){return ((n-7)*96+48)<<16;}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static void move(GameWorld w,int dx,int dz){w.movePlayer(dz*(6<<16),dx*(6<<16),0);w.updateTick();}
    private static int platform(GameWorld w){for(int i=0;i<w.propCount;i++)if(w.propModelId[i]==MovingPlatforms.MODEL)return i;throw new AssertionError("missing ferry");}
    private static void test(int level,int bankX,int bankY,int dx,int dz,int endX,int endY){
        GameWorld w=new GameWorld();w.loadLevel(level-1); w.playerBody.rotation=0;
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        int p=platform(w);check(w.movingPlatforms!=null,"platform failed to load");
        check(w.getSectorDataAtPoint(c(bankX),c(bankY)).floorHeight==24,"boarding bank missing");
        w.playerBody.x=c(bankX);w.playerBody.z=c(bankY);w.health=100;w.armor=0;
        w.triggerJump();
        for(int i=0;i<16;i++)move(w,dx,dz);
        for(int i=0;i<25 && !(w.jumpOffset==MovingPlatforms.TOP && w.jumpVel==0);i++)w.updateTick();
        check(w.jumpOffset==MovingPlatforms.TOP && w.jumpVel==0 && w.movingPlatforms.supports(w),"did not land on moving platform level="+level+" offset="+(w.jumpOffset>>16));
        int x=w.playerBody.x,z=w.playerBody.z,hp=w.health;
        for(int i=0;i<30;i++)w.updateTick();
        check(w.playerBody.x!=x || w.playerBody.z!=z,"platform did not carry player");
        check(w.health==hp && w.movingPlatforms.supports(w),"lava damaged rider or rider fell");
        for(int i=0;i<600 && (w.propX[p]!=c(endX) || w.propZ[p]!=c(endY));i++)w.updateTick();
        check(w.propX[p]==c(endX) && w.propZ[p]==c(endY),"platform failed to reach far end");
        w.triggerJump();check(w.jumpVel>0,"cannot jump from moving platform");
        for(int i=0;i<20;i++)move(w,dx,dz);
        for(int i=0;i<40;i++)w.updateTick();
        check(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z).floorHeight==24 && w.jumpOffset==0,"failed to disembark ferry level="+level+" x="+(w.playerBody.x>>16)+" z="+(w.playerBody.z>>16));
        w.loadLevel(level-1);p=platform(w);check(w.propX[p]==c(bankX+dx) && w.propZ[p]==c(bankY+dz),"platform did not reset");
    }
    static void cross(GameWorld w,int fromX,int fromY,int toX,int toY) {
        int dx=Integer.signum(toX-fromX), dz=Integer.signum(toY-fromY);
        int startX=c(fromX+dx),startZ=c(fromY+dz),endX=c(toX-dx),endZ=c(toY-dz),p=-1;
        MovingPlatforms f=w.movingPlatforms;
        check(f!=null,"route needs ferry");
        for(int i=0;i<f.count;i++) if ((f.ax[i]==startX && f.az[i]==startZ && f.bx[i]==endX && f.bz[i]==endZ)
                || (f.bx[i]==startX && f.bz[i]==startZ && f.ax[i]==endX && f.az[i]==endZ)) p=f.slot[i];
        check(p>=0,"no ferry for route");
        // Wait for a fresh arrival, to retain the whole boarding pause.
        boolean away=w.propX[p]!=startX || w.propZ[p]!=startZ;
        for(int i=0;i<900 && !(away && w.propX[p]==startX && w.propZ[p]==startZ);i++) {
            w.updateTick(); if(w.propX[p]!=startX || w.propZ[p]!=startZ) away=true;
        }
        check(away && w.propX[p]==startX && w.propZ[p]==startZ,"ferry never arrived");
        int hp=w.health;w.triggerJump();
        for(int i=0;i<16;i++)move(w,dx,dz);
        for(int i=0;i<50 && !(w.jumpOffset==MovingPlatforms.TOP && w.jumpVel==0);i++)w.updateTick();
        check(w.jumpOffset==MovingPlatforms.TOP && w.jumpVel==0 && f.supports(w),"could not board ferry");
        for(int i=0;i<900 && (w.propX[p]!=endX || w.propZ[p]!=endZ);i++)w.updateTick();
        check(w.propX[p]==endX && w.propZ[p]==endZ && f.supports(w),"ferry ride failed");
        w.triggerJump();
        for(int i=0;i<16;i++)move(w,dx,dz);
        for(int i=0;i<45;i++)w.updateTick();
        for(int i=0;i<50 && (Math.abs(w.playerBody.x-c(toX))>1000 || Math.abs(w.playerBody.z-c(toY))>1000);i++) {
            int x=c(toX)-w.playerBody.x,z=c(toY)-w.playerBody.z,step=6<<16;
            w.movePlayer(Math.max(-step,Math.min(step,z)),Math.max(-step,Math.min(step,x)),0); w.updateTick();
        }
        check(Math.abs(w.playerBody.x-c(toX))<=1000 && Math.abs(w.playerBody.z-c(toY))<=1000,"ferry disembark failed at "+(w.playerBody.x>>16)+","+(w.playerBody.z>>16));
        check(w.health==hp,"lava damage on ferry crossing");
    }
    private static void visibleAndHazard(int fast) {
        PortalRenderer.setFastResolution(fast!=0);
        GameWorld w=new GameWorld();w.loadLevel(12);w.playerBody.x=c(3);w.playerBody.z=c(8);
        w.playerBody.rotation=MathUtils.QUARTER_CIRCLE;
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        int p=platform(w);int[] with=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(with);
        w.propActive[p]=false;int[] without=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(without);
        int diff=0;for(int i=0;i<with.length;i++)if(with[i]!=without[i])diff++;
        check(diff>15,"ferry not visible, resolution="+fast+" changed="+diff);
        w.propActive[p]=true;
        // Walking over the gap is not equivalent to jumping onto the deck.
        w.health=100;w.armor=0;w.playerBody.rotation=0;
        for(int i=0;i<16;i++)move(w,1,0);
        for(int i=0;i<40;i++)w.updateTick();
        check(w.jumpOffset==0 && w.health<100,"walking off ledge should land in damaging lava");
    }
    public static void main(String[] args){
        visibleAndHazard(0);visibleAndHazard(1);PortalRenderer.setFastResolution(false);
        test(13,3,8,1,0,8,8);
        test(14,4,7,0,1,4,10);
        test(15,25,9,0,1,25,12);
        test(16,3,7,1,0,8,7);
        System.out.println("Moving ferries: jump aboard, ride over lava, jump off and reset OK");
    }
}
