package chasm;

/** Episode-one encounter uses its own packed model and participates in clearance. */
public final class SarcophagusTest {
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) {
        GameWorld w=new GameWorld(); w.loadLevel(3);
        int boss=-1;
        for(int i=0;i<w.monCount;i++) if(w.monType[i]==11) boss=i;
        check(boss>=0,"missing Sarcophagus");
        Model3D model=w.polyRenderer.getModel(GameWorld.monsterModelId(11));
        check(model!=null && model.fCount>0,"missing boss model");
        for(int i=0;i<w.monCount;i++) if(i!=boss) w.damageMonster(i,10000);
        w.interactOrNextLevel(); check(!w.levelCompleted,"boss skipped");
        w.damageMonster(boss,10000);
        check(w.monState[boss]==GameWorld.MSTATE_DEAD,"boss not defeated");
        w.interactOrNextLevel(); check(w.levelCompleted,"encounter cannot finish");
        System.out.println("Sarcophagus model, damage and mission clearance verified (placeholder gun combat)");
    }
}
