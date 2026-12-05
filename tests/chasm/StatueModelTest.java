package chasm;

import java.util.Arrays;

/** Verify flush wall placement, the two-sided encounter mesh and its rendering. */
public final class StatueModelTest {
    static void require(boolean ok,String msg) { if(!ok) throw new AssertionError(msg); }
    static int c(int n) {return ((n-7)*96+48)<<16;}
    static int[] render(GameWorld w){int[] pixels=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(pixels);return pixels;}
    static int diff(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
    static void checkMesh() {
        GameWorld w=new GameWorld();
        Model3D single=w.polyRenderer.getModel(31), both=w.polyRenderer.getModel(GameWorld.SPHINX_STATUE_MODEL);
        require(single!=null && both!=null && both!=single,"missing separate two-sided statue");
        require(both.vCount==2*single.vCount && both.tCount==2*single.tCount, "statue halves missing");
        require(both.vCount<=256 && both.tCount<=384 && Arrays.equals(single.texData,both.texData), "statue exceeds renderer limits or missing atlas");
        for(int i=0;i<single.vCount;i++) {
            int a=i*3,b=(single.vCount+i)*3;
            require(both.frameVerts[0][a]==-both.frameVerts[0][b] && both.frameVerts[0][a+1]==-both.frameVerts[0][b+1] && both.frameVerts[0][a+2]==both.frameVerts[0][b+2], "back is not a rotated front");
        }
        for(int t=0;t<single.tCount;t++) {
            int b=t+single.tCount;
            require((both.triV0[b]&255)==(single.triV0[t]&255)+single.vCount &&
                    (both.triV1[b]&255)==(single.triV1[t]&255)+single.vCount &&
                    (both.triV2[b]&255)==(single.triV2[t]&255)+single.vCount, "back triangle winding");
            for(int j=0;j<3;j++) require(both.triU[3*b+j]==single.triU[3*t+j] && both.triV[3*b+j]==single.triV[3*t+j], "back texture coordinates");
        }
        require(GameWorld.monsterModelId(12)==GameWorld.monsterModelId(11) && GameWorld.monsterModelId(12)==37, "guardian is not Sarcophagus");
        Model3D boss=w.polyRenderer.getModel(37);
        require(boss!=null && boss.submodels!=null && boss.submodels.length==3,"Sarcophagus fragments missing");
        for(int i=0;i<3;i++) require(boss.submodels[i].vCount>0 && boss.submodels[i].tCount>0 && boss.submodels[i].texData==boss.texData,"empty or untextured Sarcophagus fragment "+i);
    }
    static void wallStatues() {
        GameWorld w=new GameWorld(); int count=0;
        Model3D statue=w.polyRenderer.getModel(31);
        int back=0; for(int i=1;i<statue.frameVerts[0].length;i+=3) if(statue.frameVerts[0][i]>back)back=statue.frameVerts[0][i];
        int backFP=back*1792;
        for(int lv=0;lv<GameWorld.NUM_LEVELS;lv++) {
            w.loadLevel(lv);
            for(int i=0;i<w.propCount;i++) if(w.propModelId[i]==31) {
                int angle=w.propAngle[i];
                require(angle==0 || angle==MathUtils.HALF_CIRCLE,"unexpected statue angle");
                int rearZ=w.propZ[i]+(angle==0?backFP:-backFP);
                boolean anchored=false;
                for(int j=0;j<w.wallDefinitions.length;j++) {
                    WallDefinition wall=w.wallDefinitions[j];
                    if(!wall.isSolid())continue;
                    Point2D a=w.vertices[wall.startVertexId&65535],b=w.vertices[wall.endVertexId&65535];
                    int left=Math.min(a.x,b.x),right=Math.max(a.x,b.x);
                    if(a.y==b.y && Math.abs(a.y-rearZ)<(1<<16) && w.propX[i]>=left && w.propX[i]<=right) anchored=true;
                }
                require(anchored,"statue back is not flush to a solid wall on level "+(lv+1));
                count++;
            }
        }
        require(count==6,"unexpected number of wall statues");
    }
    static void renderBothSides() {
        GameWorld w=new GameWorld();w.loadLevel(7);
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        int p=-1;for(int i=0;i<w.propCount;i++){if(w.propModelId[i]==40)p=i;else w.propActive[i]=false;}
        require(p>=0,"missing boss statue");
        for(int fast=0;fast<2;fast++) for(int shade=0;shade<2;shade++) {
            PortalRenderer.setFastResolution(fast!=0);
            w.polyRenderer.shadingMode=shade==0?PolyRenderer3D.SHADE_TEXTURE:PolyRenderer3D.SHADE_VERTEX_PAINT;
            int[] singleCounts=new int[2];
            for(int side=0;side<2;side++) {
                w.playerBody.x=c(side==0?15:19);w.playerBody.z=c(12);
                w.playerBody.rotation=MathUtils.QUARTER_CIRCLE*(side==0?1:3);
                w.propModelId[p]=40;int[] both=render(w);
                w.propModelId[p]=31;int[] single=render(w);
                w.propActive[p]=false;int[] empty=render(w);w.propActive[p]=true;
                require(diff(both,empty)>20,"boss statue missing on side "+side+" fast="+fast+" shade="+shade);
                singleCounts[side]=diff(single,empty);
            }
            require(singleCounts[0]>20 && singleCounts[1]<10,"test did not distinguish the original open back");
        }
        PortalRenderer.setFastResolution(false);
    }
    static void renderGuardian() {
        GameWorld w=new GameWorld(); w.loadLevel(7); int boss=-1;
        for(int i=0;i<w.monCount;i++) {if(w.monType[i]==12)boss=i;w.monState[i]=GameWorld.MSTATE_INACTIVE;}
        for(int i=0;i<w.propCount;i++)w.propActive[i]=false;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        require(boss>=0,"missing guardian");
        w.playerBody.x=c(15); w.playerBody.z=c(12); w.playerBody.rotation=MathUtils.QUARTER_CIRCLE;
        w.monX[boss]=c(17);w.monZ[boss]=c(12);w.monSector[boss]=w.getSectorAtPoint(w.monX[boss],w.monZ[boss]);
        w.polyRenderer.shadingMode=PolyRenderer3D.SHADE_TEXTURE;
        int[] empty=render(w); w.monState[boss]=GameWorld.MSTATE_IDLE;int[] bossImage=render(w);
        require(diff(empty,bossImage)>500,"Sarcophagus guardian not visibly rendered");
        w.damageMonster(boss, 599);
        require(w.monState[boss]!=GameWorld.MSTATE_DEAD && (w.monPartMask[boss] & ~Model3D.MASK_WEAPON_FIRE)==Model3D.MASK_INTACT_DEFAULT,"guardian must stay intact until death");
        w.damageMonster(boss, 1);
        for(int i=0;i<4;i++) w.updateTick();
        int[] withParts=render(w);
        for(int i=0;i<GameWorld.MAX_LIMBS;i++) w.limbActive[i]=false;
        int[] noParts=render(w);
        require(diff(withParts,noParts)>20,"Sarcophagus death fragments do not render");
    }
    public static void main(String[] args) {checkMesh();wallStatues();renderBothSides();renderGuardian();System.out.println("Six flush wall statues; boss statue textured on both sides; Sarcophagus guardian rendered OK");}
}
