package chasm;

import java.io.DataInputStream;

/** Verify both the shipped sidecars and the loaded levels contain no key pickups. */
public final class KeyPosTest {
    public static void main(String[] args) throws Exception {
        GameWorld w = new GameWorld();
        for (int lv = 0; lv < GameWorld.NUM_LEVELS; lv++) {
            DataInputStream in = new DataInputStream(KeyPosTest.class.getResourceAsStream(
                    "/levels/entities" + (lv + 1) + ".bin"));
            for (int j = 0; j < 5; j++) in.readShort();
            int monsters = in.readUnsignedShort();
            for (int j = 0; j < monsters; j++) {
                in.readUnsignedByte(); in.readShort(); in.readShort(); in.readUnsignedByte();
            }
            int items = in.readUnsignedShort();
            for (int i = 0; i < items; i++) {
                int id = in.readUnsignedByte(); in.readShort(); in.readShort();
                if (id >= GameWorld.ITEM_KEY_RED && id <= GameWorld.ITEM_KEY_BLUE)
                    throw new AssertionError("key in sidecar for level " + (lv + 1));
            }
            in.close();
            w.loadLevel(lv);
            for (int i = 0; i < w.itemCount; i++) {
                int id = w.itemModelId[i];
                if (id >= GameWorld.ITEM_KEY_RED && id <= GameWorld.ITEM_KEY_BLUE)
                    throw new AssertionError("key loaded on level " + (lv + 1));
            }
        }
        System.out.println("No key pickups in sidecars or loaded levels");
    }
}
