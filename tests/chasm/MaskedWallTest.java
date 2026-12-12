package chasm;

import java.util.Arrays;

/** Pixel and collision tests for portal-mounted transparent fences. */
public final class MaskedWallTest {
    private static void require(boolean value, String msg) { if (!value) throw new AssertionError(msg); }
    private static int[] render(GameWorld w, boolean masked) {
        PortalRenderer.drawMaskedWalls=masked;
        Arrays.fill(PortalRenderer.screenBuffer, 0x12345678);
        int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE];
        w.render3DView(out); return out;
    }
    private static int c(int n) { return ((n-7)*96+48)<<16; }
    public static void main(String[] args) {
        GameWorld w=new GameWorld(); w.loadLevel(0);
        int fences=0;
        for (int i=0;i<w.wallDefinitions.length;i++) {
            WallDefinition wall=w.wallDefinitions[i];
            if (!wall.isMaskedFence()) continue;
            fences++;
            Texture tex=LevelLoader.getTexture(wall.frontSurface.mainTextureId);
            require(tex.transparentMask!=0, "fence texture has no transparent index");
            require(CollisionSystem.isWallBlockingPlayer(wall.frontSurface.linkedSector,wall,0), "fence is not solid");
        }
        require(fences>0,"no masked fences in level");
        for(int i=0;i<w.monCount;i++) w.monState[i]=GameWorld.MSTATE_INACTIVE;
        w.playerBody.x=c(9); w.playerBody.z=c(12); w.playerBody.rotation=MathUtils.QUARTER_CIRCLE;
        require(w.hasLineOfSight(c(9),c(12),c(10),c(12)), "fence should allow sight/shots");
        for(int i=0;i<20;i++) w.movePlayer(6<<16,0,0);
        require(w.playerBody.x < ((10-7)*96 << 16), "player crossed solid fence");
        w.playerBody.x=c(9); w.playerBody.z=c(12);
        int[] background=render(w,false), withFence=render(w,true);
        int changed=0, retained=0;
        for(int y=40;y<200;y++) for(int x=40;x<200;x++) {
            int p=y*PortalRenderer.VIEWPORT_WIDTH+x;
            if (background[p]!=withFence[p]) changed++; else retained++;
        }
        require(changed>100 && retained>100, "fence has no visible bars or transparent holes: " + changed+"/"+retained);

        // A model in front of the fence must be drawn on top of it, rather than
        // being covered by the deferred masked portal pass.
        w.monState[0]=GameWorld.MSTATE_IDLE;
        w.monX[0]=w.playerBody.x+(30<<16); w.monZ[0]=w.playerBody.z;
        w.monSector[0]=w.getSectorAtPoint(w.monX[0],w.monZ[0]);
        int[] nearNoFence=render(w,false), nearFence=render(w,true);
        int covered=0, mistakes=0;
        for(int i=0;i<background.length;i++) {
            if (background[i]!=withFence[i] && nearNoFence[i]!=background[i]) {
                covered++;
                if (nearNoFence[i]!=nearFence[i]) mistakes++;
            }
        }
        require(covered>10, "near model did not overlap fence");
        require(mistakes==0, "fence incorrectly covered near model: " + mistakes + "/" + covered);
        // An enemy behind the fence should be covered by bars but visible in holes.
        w.monX[0]=c(10); w.monZ[0]=c(12);
        w.monSector[0]=w.getSectorAtPoint(w.monX[0],w.monZ[0]);
        int[] farNoFence=render(w,false), farFence=render(w,true);
        int farBars=0, farHoles=0;
        for (int i=0;i<background.length;i++) {
            if (farNoFence[i]==background[i]) continue;
            if (farNoFence[i] != farFence[i]) farBars++;
            else farHoles++;
        }
        require(farBars>10 && farHoles>10, "far model not correctly masked: " + farBars + "/" + farHoles);
        PortalRenderer.drawMaskedWalls=true;
        System.out.println("Masked fence: background visible through holes, " + changed + " bar pixels, player blocked, near model occludes");
    }
}
