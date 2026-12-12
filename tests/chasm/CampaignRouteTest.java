package chasm;

import java.io.BufferedReader;
import java.io.FileReader;

/** Walk BFS routes in the loaded C3B using actual movement, collision and jump ticks. */
public final class CampaignRouteTest {
    private static int[] line(BufferedReader r) throws Exception {
        String[] parts = r.readLine().split(" ");
        int[] v = new int[parts.length];
        for (int i = 0; i < v.length; i++) v[i] = Integer.parseInt(parts[i]);
        return v;
    }
    private static int coord(int cell) { return ((cell - 7) * 96 + 48) << 16; }
    private static void require(boolean b, String msg) { if (!b) throw new AssertionError(msg); }
    public static void main(String[] args) throws Exception {
        BufferedReader in = new BufferedReader(new FileReader("/tmp/chasm_campaign_paths.txt"));
        int levels = Integer.parseInt(in.readLine());
        require(levels == GameWorld.NUM_LEVELS, "wrong mission count");
        for (int lv=0; lv<levels; lv++) {
            GameWorld w = new GameWorld(); w.loadLevel(lv);
            int n = Integer.parseInt(in.readLine());
            require(n <= 256, "level too large");
            for (int i=0; i<n; i++) {
                int[] c=line(in);
                SectorData s=w.getSectorDataAtPoint(coord(c[0]),coord(c[1]));
                require(s != null && s.floorHeight == c[2], "BSP floor mismatch level " + (lv+1) + " cell " + c[0]+","+c[1]);
            }
            int len = Integer.parseInt(in.readLine()); int[][] route = new int[len][];
            for(int i=0;i<len;i++) route[i]=line(in);
            require(w.playerBody.x==coord(route[0][0]) && w.playerBody.z==coord(route[0][1]), "wrong spawn");
            require(w.monCount>0, "no enemies");
            w.interactOrNextLevel(); require(!w.levelCompleted, "exit bypass with enemies alive");
            for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_DEAD;
            // Killing enemies alone must not automatically end the level.
            w.updateTick(); require(!w.levelCompleted, "level ended without pressing *");
            w.playerBody.rotation=0;
            boolean jumped = false;
            for(int p=1;p<len;p++) {
                int tx=coord(route[p][0]), tz=coord(route[p][1]);
                if (Math.abs(route[p][0]-route[p-1][0])+Math.abs(route[p][1]-route[p-1][1])>1) {
                    MovingPlatformTest.cross(w,route[p-1][0],route[p-1][1],route[p][0],route[p][1]);
                    jumped=true;
                    continue;
                }
                boolean high = route[p][2] > route[p-1][2]+16;
                if (high) {
                    // Bump the ledge repeatedly without jumping: it must stay blocking.
                    for (int k=0; k<12; k++) {
                        int dx=tx-w.playerBody.x, dz=tz-w.playerBody.z;
                        int step=6<<16;
                        w.movePlayer(dz > 0 ? step : dz < 0 ? -step : 0,
                                     dx > 0 ? step : dx < 0 ? -step : 0, 0);
                        w.updateTick();
                    }
                    require(w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z).floorHeight == route[p-1][2],
                            "ledge could be walked onto in level " + (lv+1));
                    w.triggerJump(); jumped=true;
                }
                int ticks=0;
                while (Math.abs(tx-w.playerBody.x)>1000 || Math.abs(tz-w.playerBody.z)>1000) {
                    int dx=tx-w.playerBody.x, dz=tz-w.playerBody.z;
                    int step=6<<16;
                    if (high && w.jumpOffset==0 && w.jumpVel==0) w.triggerJump();
                    int forward=dz > step ? step : dz < -step ? -step : dz;
                    int strafe=dx > step ? step : dx < -step ? -step : dx;
                    w.movePlayer(forward,strafe,0); w.updateTick();
                    if (++ticks>100) throw new AssertionError("stuck on level " + (lv+1) + " route segment " + p + " at " + (w.playerBody.x>>16) + "," + (w.playerBody.z>>16));
                }
            }
            require(jumped, "no mandatory jump in route");
            require(!w.levelCompleted, "level completed without pressing *");
            w.interactOrNextLevel();
            require(w.levelCompleted, "* did not complete cleared level");
            System.out.println("Level " + (lv+1) + ": all " + n + " cell heights and " + len + " route cells verified by runtime movement");
        }
        in.close();
    }
}
