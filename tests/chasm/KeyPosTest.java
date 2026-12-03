package chasm;

/** Every shipped level has its own green access card in a real sector. */
public final class KeyPosTest {
    public static void main(String[] args) {
        GameWorld w = new GameWorld();
        for (int lv=0;lv<GameWorld.NUM_LEVELS;lv++) {
            w.loadLevel(lv);
            boolean green=false;
            for (int i=0;i<w.itemCount;i++) {
                if (w.itemModelId[i] == GameWorld.ITEM_KEY_GREEN) {
                    if (!w.itemActive[i] || w.itemSector[i] == null) throw new AssertionError("bad green card");
                    green=true;
                }
            }
            if (!green) throw new AssertionError("missing green card on level " + (lv+1));
        }
        System.out.println("Green access cards placed in all shipped missions");
    }
}
