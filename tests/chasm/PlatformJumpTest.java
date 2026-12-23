package chasm;

import java.lang.reflect.Method;

/** Actual movement across a two-sector portal, including clearance and landing. */
public final class PlatformJumpTest {
    private static Method tick;
    private static void require(boolean value, String msg) { if (!value) throw new AssertionError(msg); }
    private static void jumpTick(GameWorld w) throws Exception { tick.invoke(w); }
    private static GameWorld world(int step, int ceiling) {
        GameWorld w = new GameWorld();
        w.sectors = new SectorData[] {
            new SectorData((short)0, (short)0, (short)96, (byte)0, (byte)0, (short)8, (short)0, (short)0),
            new SectorData((short)1, (short)step, (short)ceiling, (byte)0, (byte)0, (short)8, (short)0, (short)0)
        };
        w.sectors[0].visitedFlags = new boolean[2]; w.sectors[1].visitedFlags = new boolean[2];
        w.setVertices(new Point2D[] {new Point2D(0, -(100<<16)), new Point2D(0, 100<<16)});
        w.wallSurfaces = new WallSurface[] {
            new WallSurface((byte)0,(byte)0,(byte)0,0,(short)0,(short)0),
            new WallSurface((byte)0,(byte)0,(byte)0,1,(short)0,(short)0)
        };
        w.wallDefinitions = new WallDefinition[] {new WallDefinition((short)0,(short)1,(short)0,(short)1,(byte)4,(byte)0,(byte)0)};
        w.wallSegments = new WallSegment[0];
        w.bspSectors = new Sector[] {new Sector((short)0,(short)0,(short)0), new Sector((short)1,(short)0,(short)0)};
        w.bspNodes = new BSPNode[] {new BSPNode(0,0,0,1<<16,32769,32768)};
        w.initializeWorld();
        w.playerBody.x = -(20<<16); w.playerBody.z = 0; w.playerBody.rotation = 0;
        return w;
    }
    private static void right(GameWorld w) { w.movePlayer(0, 7<<16, 0); }
    private static void left(GameWorld w) { w.movePlayer(0, -(7<<16), 0); }

    public static void main(String[] args) throws Exception {
        tick = GameWorld.class.getDeclaredMethod("updateJump"); tick.setAccessible(true);
        GameWorld low = world(12, 96);
        for (int i = 0; i < 5; i++) right(low);
        require(low.playerBody.x > 0 && low.jumpOffset == 0, "low step must be walkable");
        GameWorld w = world(24, 96);
        for (int i = 0; i < 5; i++) right(w);
        require(w.playerBody.x < 0, "24-unit ledge must block walking");
        w.triggerJump();
        for (int i = 0; i < 8; i++) jumpTick(w);
        require(w.jumpOffset >= 24<<16, "jump must reach platform height");
        int before = w.jumpOffset;
        for (int i = 0; i < 4 && w.playerBody.x <= 0; i++) right(w);
        require(w.playerBody.x > 0, "jump must cross high ledge");
        require((24<<16) + w.jumpOffset == before, "jump height must remain continuous at portal");
        for (int i = 0; i < 40; i++) jumpTick(w);
        require(w.jumpOffset == 0 && w.jumpVel == 0, "landing on high platform");
        for (int i = 0; i < 5 && w.playerBody.x >= 0; i++) left(w);
        require(w.playerBody.x < 0 && w.jumpOffset == (24<<16), "step down must start falling from platform height");
        for (int i = 0; i < 40; i++) jumpTick(w);
        require(w.jumpOffset == 0 && w.jumpVel == 0, "landing after stepping down");
        GameWorld solid = world(0, 96);
        solid.wallDefinitions[0] = new WallDefinition((short)0,(short)1,(short)0,(short)1,(byte)1,(byte)0,(byte)0);
        solid.wallDefinitions[0].initializeWall(solid);
        solid.triggerJump(); for (int i = 0; i < 8; i++) jumpTick(solid);
        for (int i = 0; i < 5; i++) right(solid);
        require(solid.playerBody.x < 0, "jump must not pass through solid walls");
        GameWorld ceiling = world(24, 70);
        ceiling.jumpOffset = 30<<16;
        require(CollisionSystem.isWallBlockingPlayer(ceiling.sectors[0], ceiling.wallDefinitions[0], ceiling.jumpOffset),
                "low ceiling must prevent entering even while jumping");
        GameWorld cramped = world(12, 60);
        cramped.playerBody.x = 20<<16;
        cramped.triggerJump(); jumpTick(cramped);
        require(cramped.jumpOffset == 0 && cramped.jumpVel == 0, "jump cannot go through ceiling");
        w.loadLevel(0); w.jumpOffset = 10<<16; w.jumpVel = 1<<16; w.loadLevel(0);
        require(w.jumpOffset == 0 && w.jumpVel == 0, "level load clears jump state");
        System.out.println("Platform jump: walkable steps, ledges, height continuity, ceiling, falls and reset OK");
    }
}
