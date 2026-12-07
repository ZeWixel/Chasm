package chasm;

/** Mission selection, combat, completion and reset in the new missions. */
public final class NextMissionsTest {
    static void require(boolean b,String text){if(!b)throw new AssertionError(text);}
    static void fight(int level,int behavior) {
        GameWorld w=new GameWorld();w.enemyBehavior=behavior;w.loadLevel(level);w.devMode=true;
        require(w.currentLevel==level && w.monCount==((level==13 || level==14) ? 10 : 8),"wrong level or enemies");
        w.interactOrNextLevel();require(!w.levelCompleted,"level can be exited with enemies alive");
        for(int i=0;i<w.monCount;i++) {
            int n=0;
            while(w.monState[i]!=GameWorld.MSTATE_DEAD && n++<30) w.damageMonster(i,24);
            require(w.monState[i]==GameWorld.MSTATE_DEAD,"enemy could not be killed level="+(level+1));
        }
        require(w.isSectorClear() && !w.levelCompleted,"clear/completion state");
        w.interactOrNextLevel();require(w.levelCompleted,"cannot complete new mission");
        w.loadLevel(level);require(!w.levelCompleted && !w.isSectorClear(),"mission did not reset");
    }
    public static void main(String[] args){
        for(int level=9;level<=14;level++)if(level!=11)for(int mode=0;mode<3;mode++)fight(level,mode);
        System.out.println("Missions 10, 11, 13, 14, 15: loading, enemy damage, completion and reset in all three difficulty modes OK");
    }
}
