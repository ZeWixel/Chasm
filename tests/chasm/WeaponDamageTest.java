package chasm;

/** Fire each actual weapon at a stationary enemy, including the Grenader blast. */
public final class WeaponDamageTest {
    static void check(boolean ok,String message) { if(!ok) throw new AssertionError(message); }
    static int c(int n) { return ((n-7)*96+48)<<16; }
    static GameWorld setup() {
        GameWorld w=new GameWorld();w.loadLevel(2);w.devMode=true;
        for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.propCount;i++) w.propActive[i]=false;
        for(int i=0;i<w.itemCount;i++) w.itemActive[i]=false;
        w.playerBody.x=c(12);w.playerBody.z=c(9);w.playerBody.rotation=MathUtils.HALF_CIRCLE;
        w.monType[0]=3;w.monX[0]=c(12);w.monZ[0]=c(8);w.monSector[0]=w.getSectorAtPoint(w.monX[0],w.monZ[0]);
        w.monState[0]=GameWorld.MSTATE_IDLE;w.monHP[0]=w.monMaxHP[0]=1000;
        return w;
    }
    static void shot(int weapon,int expected) {
        GameWorld w=setup();w.weaponOwned[weapon]=true;w.ammo[weapon]=100;w.curWeapon=weapon;
        check(w.fireWeapon(),"could not fire weapon "+weapon);
        if(weapon>=3) for(int i=0;i<12;i++)w.updateTick();
        check(w.monHP[0]==1000-expected,"weapon "+weapon+" dealt "+(1000-w.monHP[0])+" rather than "+expected);
    }
    static void grenadeSplash() {
        GameWorld w=setup();w.weaponOwned[5]=true;w.ammo[5]=10;w.curWeapon=5;
        w.monType[1]=3;w.monX[1]=c(12)+(80<<16);w.monZ[1]=c(8);
        w.monSector[1]=w.getSectorAtPoint(w.monX[1],w.monZ[1]);
        w.monState[1]=GameWorld.MSTATE_IDLE;w.monHP[1]=w.monMaxHP[1]=1000;
        check(w.fireWeapon(),"grenade fire");for(int i=0;i<12;i++)w.updateTick();
        int splash=1000-w.monHP[1];
        check(w.monHP[0]==900,"direct grenade was lost or applied twice");
        check(splash>0 && splash<100,"missing or excessive grenade splash "+splash);
    }
    static void turretNoLimbs() {
        GameWorld w=setup();w.monHP[0]=w.monMaxHP[0]=120;w.weaponOwned[1]=true;w.ammo[1]=10;w.curWeapon=1;
        check(w.fireWeapon() && w.monHP[0]==56,"shotgun damage to turret");
        check(w.limbsSevered==0 && w.monPartMask[0]==Model3D.MASK_INTACT_DEFAULT,"turret wrongly dismembered");
    }
    public static void main(String[] args) {
        int[] values={25,64,10,30,40,100};
        for(int i=0;i<values.length;i++)shot(i,values[i]);
        grenadeSplash();turretNoLimbs();
        System.out.println("Original weapon power for six slots and Grenader direct/splash damage OK");
    }
}
