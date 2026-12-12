package chasm;
/** Verify safe openings and that every barrel can damage a nearby regular enemy. */
public final class EncounterPlacementTest {
    static void check(boolean v,String msg) { if(!v) throw new AssertionError(msg); }
    static boolean shootFromSafePosition(GameWorld w, int level, int barrel, int target) {
        for (int y=0; y<20; y++) for (int x=0; x<30; x++) {
            int px=((x-7)*96+48)<<16, pz=((y-7)*96+48)<<16;
            int dx=(px-w.propX[barrel])>>16, dz=(pz-w.propZ[barrel])>>16;
            int d2=dx*dx+dz*dz;
            SectorData sector=w.getSectorDataAtPoint(px,pz);
            if (d2<210*210 || d2>600*600 || sector==null || sector.ceilingHeight<=sector.floorHeight
                    || sector.getSectorType()==104 || !w.hasLineOfSight(px,pz,w.propX[barrel],w.propZ[barrel])) continue;
            boolean occupied=false;
            for(int m=0;m<w.monCount;m++) if(w.monState[m]!=GameWorld.MSTATE_DEAD && w.monState[m]!=GameWorld.MSTATE_INACTIVE
                    && Math.abs(px-w.monX[m])<(25<<16) && Math.abs(pz-w.monZ[m])<(25<<16)) occupied=true;
            for(int p=0;p<w.propCount;p++) if(w.propActive[p] && w.propHalfX[p]>0
                    && Math.abs(px-w.propX[p])<w.propHalfX[p]+(20<<16) && Math.abs(pz-w.propZ[p])<w.propHalfZ[p]+(20<<16)) occupied=true;
            if(occupied) continue;
            w.playerBody.x=px; w.playerBody.z=pz;
            w.playerBody.rotation=MathUtils.fastAtan2(w.propX[barrel]-px,w.propZ[barrel]-pz);
            int before=w.monHP[target], health=w.health;
            w.weaponCooldown=0; w.fireWeapon(); w.weaponCooldown=0; w.fireWeapon();
            if(!w.propActive[barrel] && w.monHP[target]<before && w.health==health) return true;
            w.loadLevel(level);
        }
        return false;
    }
    public static void main(String[] args) {
        int barrels=0;
        for(int level=0;level<GameWorld.NUM_LEVELS;level++) {
            GameWorld w=new GameWorld(); w.setDifficulty(GameWorld.ENEMY_AGGRESSIVE); w.loadLevel(level);
            for(int m=0;m<w.monCount;m++) {
                long dx=(w.monX[m]-w.playerBody.x)>>16,dz=(w.monZ[m]-w.playerBody.z)>>16;
                check(dx*dx+dz*dz>=576L*576L,"enemy too close at spawn, level "+(level+1)+" monster "+m);
            }
            for(int tick=0;tick<60;tick++) w.updateTick();
            check(w.health==GameWorld.NOMINAL_HEALTH,"opening caused damage by tick 60, level "+(level+1)+" hp="+w.health);
            for(int tick=60;tick<120;tick++) w.updateTick();
            check(w.health>=50 && !w.gameOver,"opening is too lethal by tick 120, level "+(level+1)+" hp="+w.health);
            w.loadLevel(level);
            for(int p=0;p<w.propCount;p++) if(w.isBarrel(p)) {
                int target=-1, distance=99999;
                for(int m=0;m<w.monCount;m++) if(w.monType[m]<11) {
                    int dx=(w.monX[m]-w.propX[p])>>16,dz=(w.monZ[m]-w.propZ[p])>>16;
                    int d=(int)Math.sqrt(dx*dx+dz*dz);
                    if(d<distance && w.hasLineOfSight(w.propX[p],w.propZ[p],w.monX[m],w.monZ[m])) {target=m;distance=d;}
                }
                check(target>=0 && distance<=145,"barrel not near visible regular enemy, level "+(level+1)+" distance="+distance);
                check(shootFromSafePosition(w,level,p,target),"no safe rifle shot to barrel with neighbour, level "+(level+1)+" barrel "+p);
                w.loadLevel(level);
                int hp=w.monHP[target]; w.damageBarrel(p,GameWorld.BARREL_HP);
                check(w.monHP[target]<hp,"barrel did not damage neighbour, level "+(level+1));
                w.loadLevel(level); barrels++;
            }
        }
        check(barrels>=8,"barrels lost");
        System.out.println("Safe 60-tick hard-mode starts on 16 missions and useful "+barrels+" barrel placements OK");
    }
}
