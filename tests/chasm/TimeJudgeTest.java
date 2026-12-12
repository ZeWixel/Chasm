package chasm;

import java.lang.reflect.Field;

/** Two-phase final encounter: actual weapons, timers, visibility and reset. */
public final class TimeJudgeTest {
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static int c(int n){return ((n-7)*96+48)<<16;}
    static int boss(GameWorld w){for(int i=0;i<w.monCount;i++)if(w.monType[i]==14)return i;throw new AssertionError("boss missing");}
    static int heart(GameWorld w){for(int i=0;i<w.propCount;i++)if(w.propModelId[i]==GameWorld.JUDGE_HEART_MODEL)return i;throw new AssertionError("heart missing");}
    static int hp(GameWorld w,int p)throws Exception{Field f=GameWorld.class.getDeclaredField("propHP");f.setAccessible(true);return ((int[])f.get(w))[p];}
    static void aim(GameWorld w,int x,int z){w.playerBody.rotation=MathUtils.fastAtan2(x-w.playerBody.x,z-w.playerBody.z);}
    static void fire(GameWorld w){check(w.fireWeapon(),"unable to fire");for(int i=0;i<GameWorld.WEAPON_COOLDOWN[w.curWeapon];i++)w.updateTick();}
    static int[] render(GameWorld w){int[] p=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(p);return p;}
    static int diff(int[]a,int[]b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
    static GameWorld setup(int ai){
        GameWorld w=new GameWorld();w.enemyBehavior=ai;w.loadLevel(15);w.health=200;w.armor=200;
        int b=boss(w);for(int i=0;i<w.monCount;i++)if(i!=b)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        w.playerBody.x=c(22);w.playerBody.z=c(15);w.polyRenderer.shadingMode=PolyRenderer3D.SHADE_TEXTURE;
        check(GameWorld.monsterModelId(14)==37 && w.monHP[b]==w.monsterMaxHealth(14),"boss fallback model or HP incorrect");
        return w;
    }
    static void fight(int ai,int fast)throws Exception{
        PortalRenderer.setFastResolution(fast!=0);GameWorld w=setup(ai);int b=boss(w),h=heart(w);
        if (ai == GameWorld.ENEMY_AGGRESSIVE) w.devMode=true; // exercise high-HP encounter without claiming a survival run
        int heartMax = ai == GameWorld.ENEMY_AGGRESSIVE ? 300 : GameWorld.JUDGE_HEART_HP;
        w.interactOrNextLevel();check(!w.levelCompleted,"exit before boss killed");
        w.playerBody.x=c(24);w.playerBody.z=c(11);aim(w,w.propX[h],w.propZ[h]);
        int[] closed=render(w);w.propActive[h]=false;int[] empty=render(w);w.propActive[h]=true;
        check(diff(closed,empty)==0,"closed heart is visible");fire(w);check(hp(w,h)==heartMax,"closed heart accepted damage");
        w.playerBody.x=c(22);w.playerBody.z=c(15);
        for(int i=0;i<200 && w.judgeStunTicks==0;i++){aim(w,w.monX[b],w.monZ[b]);fire(w);}
        check(w.judgeStunTicks>0 && w.monState[b]!=GameWorld.MSTATE_DEAD && w.monHP[b]==w.monMaxHP[b]/2,"rifle cannot stun boss");
        int bx=w.monX[b],bz=w.monZ[b], before=w.monHP[b];w.damageMonster(b,50000);
        check(w.monHP[b]==before,"stunned boss should not die by shots");
        for(int i=0;i<10;i++)w.updateTick();check(w.monX[b]==bx && w.monZ[b]==bz,"stunned boss moved");
        int[][] views={{24,11},{22,9},{24,8},{25,9}};
        for(int i=0;i<views.length;i++){
            w.playerBody.x=c(views[i][0]);w.playerBody.z=c(views[i][1]);aim(w,w.propX[h],w.propZ[h]);
            int[] visible=render(w);w.propActive[h]=false;int[] hidden=render(w);w.propActive[h]=true;
            check(diff(visible,hidden)>12,"exposed heart not visible from side "+i+" fast="+fast);
        }
        w.playerBody.x=c(24);w.playerBody.z=c(11);aim(w,w.propX[h],w.propZ[h]);
        for(int i=0;i<25 && w.propActive[h];i++){aim(w,w.propX[h],w.propZ[h]);fire(w);}
        check(!w.gameOver && !w.propActive[h] && w.monState[b]==GameWorld.MSTATE_DEAD,"rifle cannot destroy the heart or player died");
        int fragments=0;for(int i=0;i<GameWorld.MAX_LIMBS;i++)if(w.limbActive[i] && w.limbMonsterType[i]==37)fragments++;
        check(fragments==3,"boss death did not spawn fragments");
        check(w.isSectorClear() && !w.levelCompleted,"boss death clear state");int kills=w.monstersKilled;w.updateTick();check(w.monstersKilled==kills,"boss counted twice");
        w.interactOrNextLevel();check(w.levelCompleted,"final mission did not complete");
        w.loadLevel(15);check(!w.levelCompleted && w.judgeStunTicks==0 && w.propActive[heart(w)] && hp(w,heart(w))==heartMax,"boss did not reset");
        w.loadLevel(0);check(w.judgeStunTicks==0,"stun leaked to other levels");
    }
    static void recover()throws Exception{
        GameWorld w=setup(GameWorld.ENEMY_SIMPLE);int b=boss(w),h=heart(w);
        w.damageMonster(b,10000);check(w.judgeStunTicks==GameWorld.JUDGE_STUN_TICKS,"large shot bypassed stun");
        w.playerBody.x=c(24);w.playerBody.z=c(11);aim(w,w.propX[h],w.propZ[h]);fire(w);
        int partial=hp(w,h);check(partial<GameWorld.JUDGE_HEART_HP,"heart not damaged");
        for(int i=0;i<GameWorld.JUDGE_STUN_TICKS;i++)w.updateTick();
        check(w.judgeStunTicks==0 && w.monHP[b]==600 && w.monState[b]!=GameWorld.MSTATE_DEAD,"boss failed to recover");
        aim(w,w.propX[h],w.propZ[h]);fire(w);check(hp(w,h)==partial,"closed heart accepted damage after recovery");
        w.damageMonster(b,10000);check(w.judgeStunTicks>0 && hp(w,h)==partial,"boss cannot be restunned or heart health reset");
    }
    static void fromSpawn()throws Exception {
        GameWorld w=new GameWorld();w.loadLevel(15);w.devMode=true;w.playerBody.rotation=0;
        int b=boss(w),h=heart(w);for(int i=0;i<w.monCount;i++)if(i!=b)w.monState[i]=GameWorld.MSTATE_DEAD;
        FutureMissionTest.walk(w,3,15,false);FutureMissionTest.walk(w,11,15,false);FutureMissionTest.walk(w,11,8,false);
        FutureMissionTest.walk(w,9,8,false);FutureMissionTest.walk(w,9,7,true);
        MovingPlatformTest.cross(w,9,7,3,7);FutureMissionTest.walk(w,2,7,false);
        check(w.hasGreenKey,"final level key missing");
        FutureMissionTest.walk(w,3,7,false);MovingPlatformTest.cross(w,3,7,9,7);
        FutureMissionTest.walk(w,9,8,false);FutureMissionTest.walk(w,11,8,false);
        FutureMissionTest.walk(w,11,14,false);FutureMissionTest.walk(w,19,14,false);
        for(int i=0;i<60 && w.judgeStunTicks==0;i++){aim(w,w.monX[b],w.monZ[b]);fire(w);}
        check(w.judgeStunTicks>0,"unable to stun boss from arena entrance");
        w.playerBody.rotation=0;FutureMissionTest.walk(w,24,14,false);FutureMissionTest.walk(w,24,11,false);
        for(int i=0;i<20 && w.propActive[h] && w.judgeStunTicks>0;i++){aim(w,w.propX[h],w.propZ[h]);fire(w);}
        check(!w.propActive[h] && w.monState[b]==GameWorld.MSTATE_DEAD,"cannot reach heart and defeat boss after walking from spawn");
        w.interactOrNextLevel();check(w.levelCompleted,"cannot finish final level after route");
    }
    static void weapons(int weapon)throws Exception {
        GameWorld w=setup(GameWorld.ENEMY_SIMPLE);int b=boss(w),h=heart(w);
        w.damageMonster(b,10000);w.playerBody.x=c(24);w.playerBody.z=c(10);
        w.weaponOwned[weapon]=true;w.ammo[weapon]=50;w.curWeapon=weapon;aim(w,w.propX[h],w.propZ[h]);
        fire(w);for(int i=0;i<35;i++)w.updateTick();
        check(hp(w,h)<GameWorld.JUDGE_HEART_HP,"weapon could not hit exposed heart: "+weapon);
    }
    static void victoryTransition() throws Exception {
        ChasmCanvas canvas=new ChasmCanvas(null,null);java.lang.reflect.Method update=ChasmCanvas.class.getDeclaredMethod("updateLogic");update.setAccessible(true);
        canvas.getWorld().loadLevel(14);canvas.getWorld().levelCompleted=true;canvas.screenState=ChasmCanvas.SCREEN_PLAYING;
        update.invoke(canvas);check(canvas.screenState==ChasmCanvas.SCREEN_BRIEFING && canvas.getWorld().currentLevel==15,"level 15 did not advance to final briefing");
        canvas.getWorld().levelCompleted=true;canvas.screenState=ChasmCanvas.SCREEN_PLAYING;
        update.invoke(canvas);check(canvas.screenState==ChasmCanvas.SCREEN_VICTORY,"cleared final level did not open victory screen");
    }
    public static void main(String[]args)throws Exception{for(int ai=0;ai<3;ai++)for(int fast=0;fast<2;fast++)fight(ai,fast);recover();fromSpawn();victoryTransition();for(int weapon=0;weapon<6;weapon++)weapons(weapon);PortalRenderer.setFastResolution(false);System.out.println("Time Judge: rifle stun, exposed heart, recovery, death and reset in all three difficulty modes/resolutions OK");}
}
