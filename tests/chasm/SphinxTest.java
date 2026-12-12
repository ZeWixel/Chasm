package chasm;

import java.lang.reflect.Field;
import java.util.Arrays;

/** Actual weapon fire, objective gating and temporary guardian encounter. */
public final class SphinxTest {
    static void check(boolean ok,String msg) { if(!ok) throw new AssertionError(msg); }
    static int c(int n) { return ((n-7)*96+48)<<16; }
    static int guardian(GameWorld w) {
        for(int i=0;i<w.monCount;i++) if(w.monType[i]==12) return i;
        throw new AssertionError("missing guardian");
    }
    static int statue(GameWorld w) {
        for(int i=0;i<w.propCount;i++) if(w.propModelId[i]==GameWorld.SPHINX_STATUE_MODEL) return i;
        throw new AssertionError("missing statue");
    }
    static int hp(GameWorld w,int p) throws Exception {
        Field f=GameWorld.class.getDeclaredField("propHP"); f.setAccessible(true); return ((int[])f.get(w))[p];
    }
    static GameWorld setup() {
        GameWorld w=new GameWorld(); w.loadLevel(7);
        int boss=guardian(w);
        for(int i=0;i<w.monCount;i++) if(i!=boss) w.monState[i]=GameWorld.MSTATE_DEAD;
        w.playerBody.x=c(15); w.playerBody.z=c(12); w.playerBody.rotation=MathUtils.QUARTER_CIRCLE;
        w.health=200; w.armor=200;
        return w;
    }
    static void shoot(GameWorld w) {
        check(w.fireWeapon(),"failed to fire");
        for(int t=0;t<GameWorld.WEAPON_COOLDOWN[w.curWeapon];t++) w.updateTick();
    }
    static void fight(int behavior) throws Exception {
        GameWorld w=setup(); w.enemyBehavior=behavior;
        int b=guardian(w), p=statue(w);
        check(w.monState[b]==GameWorld.MSTATE_DORMANT,"guardian not dormant");
        check(w.monMaxHP[b]==600 && w.monHP[b]==600,"guardian boss HP");
        check(GameWorld.monsterModelId(w.monType[b])==37 && w.polyRenderer.getModel(37)!=null,"guardian must use Sarcophagus model");
        w.interactOrNextLevel(); check(!w.levelCompleted && !w.isSectorClear(),"dormant guardian allowed exit");
        check("SHOOT THE STATUE".equals(w.hudMessage), "missing dormant guardian hint");
        w.damageMonster(b, 10000);
        check(w.monState[b] == GameWorld.MSTATE_DORMANT,"hidden guardian accepted damage");
        int[] a=new int[PortalRenderer.SCREEN_BUFFER_SIZE], z=new int[a.length];
        w.render3DView(a); w.monState[b]=GameWorld.MSTATE_INACTIVE; w.render3DView(z);
        check(Arrays.equals(a,z),"dormant guardian visibly rendered"); w.monState[b]=GameWorld.MSTATE_DORMANT;
        check(hp(w,p)==360,"statue health");
        for(int i=0;i<7;i++) shoot(w);
        check(hp(w,p)==185 && w.monState[b]==GameWorld.MSTATE_DORMANT,"early release or rifle miss");
        shoot(w);
        check(hp(w,p)==160 && w.monState[b]!=GameWorld.MSTATE_DORMANT && w.isCrackedStatue(p),"guardian not released");
        w.interactOrNextLevel(); check(!w.levelCompleted,"exited with boss alive");
        for(int i=0;i<50 && w.propActive[p] && !w.gameOver;i++) shoot(w);
        check(!w.gameOver,"player died during scripted rifle fight, mode="+behavior);
        check(!w.propActive[p],"cannot destroy statue during guardian fight, mode="+behavior+" hp="+hp(w,p));
        check(w.monState[b]==GameWorld.MSTATE_DEAD && w.isSectorClear(),"destroying statue did not defeat guardian");
        int fragments=0;for(int i=0;i<GameWorld.MAX_LIMBS;i++)if(w.limbActive[i] && w.limbMonsterType[i]==37)fragments++;
        check(fragments==3,"statue destruction should dismember the released guardian");
        check(!w.levelCompleted,"level ended without *"); int kills=w.monstersKilled;
        w.updateTick();check(w.monstersKilled==kills,"boss counted twice");
        w.interactOrNextLevel(); check(w.levelCompleted,"* did not complete mission");
        w.loadLevel(7);check(w.monState[guardian(w)]==GameWorld.MSTATE_DORMANT && w.propActive[statue(w)] && !w.isCrackedStatue(statue(w)),"encounter failed to reset");
    }
    // A guardian standing directly between player and statue previously absorbed
    // every shot without taking damage, making this position effectively unwinnable.
    static void blockedStatue(int behavior) throws Exception {
        GameWorld w=setup(); w.enemyBehavior=behavior; w.devMode=true;
        int b=guardian(w), p=statue(w);
        for (int i=0;i<8;i++) shoot(w);
        check(w.monState[b]!=GameWorld.MSTATE_DORMANT, "guardian did not awaken");
        w.monX[b]=c(16); w.monZ[b]=c(12);
        w.monSector[b]=w.getSectorAtPoint(w.monX[b],w.monZ[b]);
        w.monState[b]=GameWorld.MSTATE_CHASE; w.monStateTick[b]=0;
        int before=w.monHP[b]; shoot(w);
        check(w.monHP[b]<before, "guardian in front of statue absorbed rifle shot");
        check((w.monPartMask[b] & ~Model3D.MASK_WEAPON_FIRE)==Model3D.MASK_INTACT_DEFAULT, "guardian lost parts before death");
        for(int i=0;i<60 && w.monState[b]!=GameWorld.MSTATE_DEAD && !w.gameOver;i++) {
            w.playerBody.rotation=MathUtils.fastAtan2(w.monX[b]-w.playerBody.x,w.monZ[b]-w.playerBody.z);
            shoot(w);
        }
        check(!w.gameOver && w.monState[b]==GameWorld.MSTATE_DEAD, "cannot defeat guardian with rifle, mode="+behavior);
        check((w.monPartMask[b] & (Model3D.MASK_LEFT_HAND | Model3D.MASK_RIGHT_HAND | Model3D.MASK_HEAD)) == 0, "guardian did not dismember on death");
        int fragments=0; for(int i=0;i<GameWorld.MAX_LIMBS;i++) if(w.limbActive[i] && w.limbMonsterType[i]==37) fragments++;
        check(fragments==3, "guardian death should spawn three actual Sarcophagus fragments, got " + fragments);
        check(w.propActive[p] && w.isSectorClear(), "guardian kill should allow completion without statue remains");
        int kills=w.monstersKilled;
        // Killing the remains later must not count the same guardian twice.
        for(int i=0;i<40 && w.propActive[p];i++) {
            w.playerBody.rotation=MathUtils.fastAtan2(w.propX[p]-w.playerBody.x,w.propZ[p]-w.playerBody.z);
            shoot(w);
        }
        check(!w.propActive[p] && w.monstersKilled==kills, "statue double-counted guardian");
        w.interactOrNextLevel(); check(w.levelCompleted, "direct guardian defeat did not complete mission");
    }
    static void shootBothFaces() throws Exception {
        for(int side=0;side<2;side++) {
            GameWorld w=setup(); int b=guardian(w), p=statue(w);
            w.playerBody.x=c(side==0?15:19); w.playerBody.z=c(12);
            w.playerBody.rotation=MathUtils.QUARTER_CIRCLE*(side==0?1:3);
            for(int i=0;i<8;i++) shoot(w);
            check(hp(w,p)==160 && w.monState[b]!=GameWorld.MSTATE_DORMANT, "statue cannot be shot from side "+side);
        }
    }
    static void weapons(int weapon) throws Exception {
        GameWorld w=setup();w.devMode=true;int p=statue(w);
        w.weaponOwned[weapon]=true;w.ammo[weapon]=50;w.curWeapon=weapon;
        check(w.fireWeapon(),"failed projectile fire");
        for(int i=0;i<30;i++) w.updateTick();
        check(hp(w,p)<360,"weapon did not damage statue, weapon="+weapon);
    }
    static void occlusion() throws Exception {
        GameWorld w=setup();int p=statue(w), m=0;
        w.monState[m]=GameWorld.MSTATE_IDLE; w.monX[m]=c(19);w.monZ[m]=c(12);w.monSector[m]=w.getSectorAtPoint(w.monX[m],w.monZ[m]);
        int enemyHP=w.monHP[m];
        check(w.fireWeapon(),"fire");check(hp(w,p)==335 && w.monHP[m]==enemyHP,"near statue did not block monster behind it");
        w=setup(); p=statue(w); m=0;
        w.monState[m]=GameWorld.MSTATE_IDLE; w.monX[m]=c(16);w.monZ[m]=c(12);w.monSector[m]=w.getSectorAtPoint(w.monX[m],w.monZ[m]);
        enemyHP=w.monHP[m];check(w.fireWeapon(),"fire at near monster");
        check(hp(w,p)==360 && w.monHP[m]<enemyHP,"statue incorrectly blocks monster in front");
        w.loadLevel(7);p=statue(w); w.playerBody.x=c(5);w.playerBody.z=c(13);w.playerBody.rotation=MathUtils.fastAtan2(w.propX[p]-w.playerBody.x,w.propZ[p]-w.playerBody.z);
        check(!w.hasLineOfSight(w.playerBody.x,w.playerBody.z,w.propX[p],w.propZ[p]),"test has no locked door in the way");
        check(w.fireWeapon(),"fire at locked door");check(hp(w,p)==360,"shot passed through locked door");
    }
    public static void main(String[] args) throws Exception {
        fight(GameWorld.ENEMY_SIMPLE);fight(GameWorld.ENEMY_MEDIUM);fight(GameWorld.ENEMY_AGGRESSIVE);
        blockedStatue(GameWorld.ENEMY_SIMPLE);blockedStatue(GameWorld.ENEMY_MEDIUM);blockedStatue(GameWorld.ENEMY_AGGRESSIVE);
        shootBothFaces();
        weapons(1);weapons(2);weapons(3);weapons(4);weapons(5);occlusion();
        System.out.println("Sphinx statue and guardian fights, blocked-statue regression, projectiles, occlusion and reset OK");
    }
}
