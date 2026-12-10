package chasm;

/** An actual chase through the light trap; no damage shortcut for the boss. */
public final class PhantomTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static int c(int n){return ((n-7)*96+48)<<16;}
    static int boss(GameWorld w){for(int i=0;i<w.monCount;i++)if(w.monType[i]==13)return i;throw new AssertionError("boss missing");}
    static int prop(GameWorld w,int id,int order){for(int i=0;i<w.propCount;i++)if(w.propModelId[i]==id && order--==0)return i;throw new AssertionError("prop missing "+id);}
    static int[] render(GameWorld w){int[] a=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(a);return a;}
    static int difference(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
    static void fight(int behavior,int fast){
        PortalRenderer.setFastResolution(fast!=0);
        GameWorld w=new GameWorld();w.loadLevel(11);w.enemyBehavior=behavior;
        int b=boss(w),light=prop(w,GameWorld.PHANTOM_LIGHT_MODEL,0);
        check(w.monHP[b]==600 && GameWorld.monsterModelId(13)==37,"boss model/health");
        check(w.polyRenderer.getModel(41)!=null,"light model missing");
        for(int i=0;i<w.monCount;i++)if(i!=b)w.monState[i]=GameWorld.MSTATE_DEAD;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        w.health=200;w.armor=200;
        w.interactOrNextLevel();check(!w.levelCompleted && !w.isSectorClear(),"exited while boss alive");
        w.damageMonster(b,100000);check(w.monHP[b]==600 && w.monState[b]!=GameWorld.MSTATE_DEAD,"phantom vulnerable to weapons");
        // Even standing in the light cannot kill him before every switch is on.
        w.monX[b]=w.propX[light];w.monZ[b]=w.propZ[light];w.monSector[b]=w.getSectorAtPoint(w.monX[b],w.monZ[b]);w.monState[b]=GameWorld.MSTATE_PAIN;
        w.updateTick();check(w.monState[b]!=GameWorld.MSTATE_DEAD,"closed light killed boss");
        // Three distinct reachable switches; pressing one repeatedly is not enough.
        for(int n=0;n<3;n++){
            int sw=prop(w,GameWorld.PHANTOM_SWITCH_MODEL,n);
            w.playerBody.x=w.propX[sw];w.playerBody.z=w.propZ[sw];
            w.interactOrNextLevel();check(w.phantomSwitchCount==n+1,"switch failed or counted twice "+n);
            w.interactOrNextLevel();check(w.phantomSwitchCount==n+1,"switch counted twice "+n);
            check(w.phantomLightOn==(n==2),"incorrect light state");
            if(n<2) {w.monX[b]=w.propX[light];w.monZ[b]=w.propZ[light];w.monState[b]=GameWorld.MSTATE_PAIN;w.monStateTick[b]=0;
                w.updateTick();check(w.monState[b]!=GameWorld.MSTATE_DEAD,"partial switches killed boss");}
        }
        w.monX[b]=w.propX[light]+(50<<16);w.monZ[b]=w.propZ[light];w.monState[b]=GameWorld.MSTATE_PAIN;w.monStateTick[b]=0;
        w.updateTick();check(w.monState[b]!=GameWorld.MSTATE_DEAD,"boss died outside the visible light");
        // Render from a cell behind the light, with and without its prop.
        w.monX[b]=c(22);w.monZ[b]=c(12);w.monSector[b]=w.getSectorAtPoint(w.monX[b],w.monZ[b]);w.monState[b]=GameWorld.MSTATE_CHASE;w.monStateTick[b]=0;
        w.playerBody.x=c(22);w.playerBody.z=c(16);w.playerBody.rotation=MathUtils.HALF_CIRCLE;
        int[] withLight=render(w);
        w.monType[b]=1;int[] stratosImage=render(w);w.monType[b]=13;
        check(difference(withLight,stratosImage)>12,"boss still renders the Stratos model");
        w.propActive[light]=false;int[] withoutLight=render(w);w.propActive[light]=true;
        check(difference(withLight,withoutLight)>20,"active floor light not rendered fast="+fast);
        for(int i=0;i<220 && w.monState[b]!=GameWorld.MSTATE_DEAD && !w.gameOver;i++)w.updateTick();
        check(!w.gameOver && w.monState[b]==GameWorld.MSTATE_DEAD,"lure failed behavior="+behavior+" fast="+fast+" boss="+(w.monX[b]>>16)+","+(w.monZ[b]>>16));
        int fragments=0;for(int i=0;i<GameWorld.MAX_LIMBS;i++)if(w.limbActive[i] && w.limbMonsterType[i]==37)fragments++;
        check(fragments==3,"Sarcophagus boss death must eject three fragments");
        int kills=w.monstersKilled;w.updateTick();check(w.monstersKilled==kills,"boss death counted twice");
        check(w.isSectorClear() && !w.levelCompleted,"boss death did not unlock completion");
        w.interactOrNextLevel();check(w.levelCompleted,"cannot finish Phantom Keep");
        w.loadLevel(11);check(!w.phantomLightOn && w.phantomSwitchCount==0 && w.phantomSwitchMask==0 && w.monState[boss(w)]!=GameWorld.MSTATE_DEAD,"encounter not reset");
        w.loadLevel(0);check(!w.phantomLightOn && w.phantomSwitchCount==0,"light leaked to another level");
    }
    static void walk(GameWorld w,int x,int z,boolean jump){
        int tx=c(x),tz=c(z);
        for(int i=0;i<500 && (Math.abs(w.playerBody.x-tx)>1000 || Math.abs(w.playerBody.z-tz)>1000);i++) {
            if(jump && w.jumpOffset==0 && w.jumpVel==0)w.triggerJump();
            int dx=tx-w.playerBody.x,dz=tz-w.playerBody.z,step=6<<16;
            w.movePlayer(Math.max(-step,Math.min(step,dz)),Math.max(-step,Math.min(step,dx)),0);
            w.updateTick();
        }
        check(Math.abs(w.playerBody.x-tx)<=1000 && Math.abs(w.playerBody.z-tz)<=1000,"walk stuck to "+x+","+z+" at "+(w.playerBody.x>>16)+","+(w.playerBody.z>>16));
    }
    static void playFromSpawn(){
        GameWorld w=new GameWorld();w.loadLevel(11);w.devMode=true;w.playerBody.rotation=0;
        int b=boss(w);for(int i=0;i<w.monCount;i++)if(i!=b)w.damageMonster(i,10000);
        walk(w,3,15,false);walk(w,11,15,false);walk(w,11,8,false);walk(w,11,6,true);walk(w,11,2,false);
        check(w.hasGoldKey,"walking did not collect the key");
        walk(w,11,6,false);walk(w,11,8,false);walk(w,11,15,false);walk(w,19,15,false);
        walk(w,19,10,false);w.interactOrNextLevel();check(w.phantomSwitchCount==1,"first switch inaccessible");
        walk(w,24,10,false);w.interactOrNextLevel();check(w.phantomSwitchCount==2,"second switch inaccessible");
        walk(w,24,17,false);w.interactOrNextLevel();check(w.phantomLightOn,"third switch inaccessible");
        walk(w,22,14,false);
        for(int i=0;i<350 && w.monState[b]!=GameWorld.MSTATE_DEAD;i++)w.updateTick();
        check(w.monState[b]==GameWorld.MSTATE_DEAD,"boss did not follow player through light in spawn-to-finish route at "+(w.monX[b]>>16)+","+(w.monZ[b]>>16)+" player="+(w.playerBody.x>>16)+","+(w.playerBody.z>>16));
        w.interactOrNextLevel();check(w.levelCompleted,"walkthrough failed to finish");
    }
    public static void main(String[] args){for(int f=0;f<2;f++)for(int ai=0;ai<3;ai++)fight(ai,f);PortalRenderer.setFastResolution(false);playFromSpawn();System.out.println("Three switches, visible light, immunity, real boss chase, player walkthrough, completion and reset OK");}
}
