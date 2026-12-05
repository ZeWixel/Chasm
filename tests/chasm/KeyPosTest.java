package chasm;

/** Each shipped mission has the key appropriate to its era. */
public final class KeyPosTest {
    public static void main(String[] args) {
        GameWorld w = new GameWorld();
        for (int lv=0;lv<GameWorld.NUM_LEVELS;lv++) {
            w.loadLevel(lv);
            boolean found=false;
            int expected = lv < 4 || lv >= 12 ? GameWorld.ITEM_KEY_GREEN : GameWorld.ITEM_KEY_GOLD;
            for (int i=0;i<w.itemCount;i++) {
                if (w.itemModelId[i] == expected) {
                    if (!w.itemActive[i] || w.itemSector[i] == null) throw new AssertionError("bad key");
                    found=true;
                }
            }
            if (!found) throw new AssertionError("missing key on level " + (lv+1));
        }
        System.out.println("Era-appropriate keys placed in all shipped missions");
    }
}
