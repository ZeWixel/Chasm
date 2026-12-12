package chasm;

/** Exercise the fan switch and an actual boss chase, in both enemy difficulty modes. */
public final class SarcophagusTest {
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    private static int findProp(GameWorld w, int model) {
        for(int p=0;p<w.propCount;p++) if(w.propModelId[p]==model) return p;
        throw new AssertionError("missing prop "+model);
    }
    private static int findBoss(GameWorld w) {
        for(int i=0;i<w.monCount;i++) if(w.monType[i]==11) return i;
        throw new AssertionError("missing boss");
    }
    private static void clearOthers(GameWorld w, int boss) {
        for(int i=0;i<w.monCount;i++) if(i!=boss) w.damageMonster(i,10000);
    }
    private static void moveTo(GameWorld w,int x,int z) {
        w.playerBody.rotation=0;
        for(int i=0;i<150;i++) {
            int dx=x-w.playerBody.x, dz=z-w.playerBody.z, speed=6<<16;
            if(Math.abs(dx)<1000 && Math.abs(dz)<1000) return;
            w.movePlayer(Math.max(-speed,Math.min(speed,dz)),Math.max(-speed,Math.min(speed,dx)),0);
            w.updateTick();
        }
        throw new AssertionError("stuck walking to trap at "+(w.playerBody.x>>16)+","+(w.playerBody.z>>16));
    }
    private static void chase(int difficulty) {
        GameWorld w=new GameWorld(); w.enemyBehavior=difficulty; w.loadLevel(3);
        int boss=findBoss(w), fan=findProp(w,GameWorld.FAN_MODEL), sw=findProp(w,GameWorld.FAN_SWITCH_MODEL);
        check(w.polyRenderer.getModel(GameWorld.monsterModelId(11))!=null,"missing boss model");
        check(w.polyRenderer.getModel(GameWorld.FAN_MODEL).fCount==8,"missing fan animation");
        clearOthers(w,boss);
        int hp=w.monHP[boss];
        w.damageMonster(boss,10000);
        check(w.monHP[boss]==hp && w.monState[boss]!=GameWorld.MSTATE_DEAD,"boss is vulnerable to weapons");
        w.interactOrNextLevel(); check(!w.levelCompleted && !w.fanOn,"remote switch or exit worked");
        // With the fan off, even a boss standing on it must survive.
        int bx=w.monX[boss], bz=w.monZ[boss];
        w.monX[boss]=w.propX[fan]; w.monZ[boss]=w.propZ[fan];
        w.monState[boss]=GameWorld.MSTATE_PAIN; w.monStateTick[boss]=0;
        w.updateTick(); check(w.monState[boss]!=GameWorld.MSTATE_DEAD,"inactive fan killed boss");
        w.monX[boss]=bx; w.monZ[boss]=bz; w.monSector[boss]=w.getSectorAtPoint(bx,bz);
        w.monState[boss]=GameWorld.MSTATE_IDLE; w.monStateTick[boss]=0;
        // Start at the actual switch, then traverse the arena under normal AI.
        w.playerBody.x=w.propX[sw]; w.playerBody.z=w.propZ[sw];
        w.interactOrNextLevel(); check(w.fanOn && !w.levelCompleted,"switch did not start fan");
        w.interactOrNextLevel(); check(!w.fanOn,"switch did not stop fan");
        w.interactOrNextLevel(); check(w.fanOn,"switch did not restart fan");
        moveTo(w,c(20),c(10));
        moveTo(w,c(20),c(13));
        for(int t=0;t<500 && w.monState[boss]!=GameWorld.MSTATE_DEAD;t++) w.updateTick();
        check(!w.gameOver, "player died during the tested lure, difficulty="+difficulty);
        check(w.monState[boss]==GameWorld.MSTATE_DEAD,"boss failed to follow player into fan, difficulty="+difficulty+" pos="+(w.monX[boss]>>16)+","+(w.monZ[boss]>>16));
        int fragments=0; for(int i=0;i<GameWorld.MAX_LIMBS;i++) if(w.limbActive[i] && w.limbMonsterType[i]==37) fragments++;
        check(fragments==3,"fan death must spawn three Sarcophagus fragments");
        check(!w.levelCompleted && w.isSectorClear(),"boss death must not auto-exit");
        w.interactOrNextLevel(); check(w.levelCompleted,"* did not finish cleared level");
        int kills=w.monstersKilled; w.updateTick(); check(w.monstersKilled==kills,"boss counted twice");
        w.loadLevel(3); check(!w.fanOn && !w.levelCompleted,"fan did not reset");
    }
    private static void animation() {
        GameWorld w=new GameWorld(); w.loadLevel(3);
        for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
        for(int p=0;p<w.propCount;p++) if(w.propModelId[p]!=GameWorld.FAN_MODEL) w.propActive[p]=false;
        w.playerBody.x=c(19); w.playerBody.z=c(15); w.playerBody.rotation=MathUtils.HALF_CIRCLE;
        w.fanOn=true; w.levelTick=0;
        int[] a=new int[PortalRenderer.SCREEN_BUFFER_SIZE], b=new int[a.length];
        w.render3DView(a); w.levelTick=2; w.render3DView(b);
        int changed=0; for(int i=0;i<a.length;i++) if(a[i]!=b[i]) changed++;
        check(changed>30,"fan animation is not visible");
    }
    public static void main(String[] args) {
        animation();
        chase(GameWorld.ENEMY_SIMPLE); chase(GameWorld.ENEMY_MEDIUM); chase(GameWorld.ENEMY_AGGRESSIVE);
        GameWorld w=new GameWorld(); w.loadLevel(3);
        int fan=findProp(w,GameWorld.FAN_MODEL), sw=findProp(w,GameWorld.FAN_SWITCH_MODEL);
        w.playerBody.x=w.propX[sw]; w.playerBody.z=w.propZ[sw]; w.interactOrNextLevel();
        w.playerBody.x=w.propX[fan]; w.playerBody.z=w.propZ[fan]; w.updateTick();
        check(w.gameOver,"active fan should kill player at its center");
        w.interactOrNextLevel(); check(!w.levelCompleted,"dead player exited");
        w.loadLevel(0); check(!w.fanOn,"fan state leaked to other levels");
        System.out.println("Fan animation, switch, immunity, hazard, reset and surviving real AI luring in all three modes OK");
    }
}
