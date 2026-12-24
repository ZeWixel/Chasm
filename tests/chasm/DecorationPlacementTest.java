package chasm;

/** TABLE1's two open sides and SWITCH01's open back are against solid walls. */
public final class DecorationPlacementTest {
    static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static int c(int n){return ((n-7)*96+48)<<16;}
    static int[] render(GameWorld w){int[] out=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(out);return out;}
    static int diff(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
    static boolean verticalWall(GameWorld w,int x,int z) {
        for(int i=0;i<w.wallDefinitions.length;i++) {
            WallDefinition q=w.wallDefinitions[i]; if(!q.isSolid())continue;
            Point2D a=w.vertices[q.startVertexId&65535],b=w.vertices[q.endVertexId&65535];
            if(a.x==b.x && Math.abs(x-a.x)<(2<<16) && z>=Math.min(a.y,b.y) && z<=Math.max(a.y,b.y))return true;
        }
        return false;
    }
    static boolean horizontalWall(GameWorld w,int x,int z) {
        for(int i=0;i<w.wallDefinitions.length;i++) {
            WallDefinition q=w.wallDefinitions[i]; if(!q.isSolid())continue;
            Point2D a=w.vertices[q.startVertexId&65535],b=w.vertices[q.endVertexId&65535];
            if(a.y==b.y && Math.abs(z-a.y)<(2<<16) && x>=Math.min(a.x,b.x) && x<=Math.max(a.x,b.x))return true;
        }
        return false;
    }
    static void placementAndRender() {
        GameWorld w=new GameWorld();int tables=0,switches=0;
        Model3D table=w.polyRenderer.getModel(44), sw=w.polyRenderer.getModel(38);
        require(table!=null && sw!=null,"models missing");
        int maxX=0,maxY=0,maxBack=0;
        for(int i=0;i<table.vCount;i++) {
            if(table.frameVerts[0][3*i]>maxX)maxX=table.frameVerts[0][3*i];
            if(table.frameVerts[0][3*i+1]>maxY)maxY=table.frameVerts[0][3*i+1];
        }
        for(int i=0;i<sw.vCount;i++) if(sw.frameVerts[0][3*i+1]>maxBack)maxBack=sw.frameVerts[0][3*i+1];
        require(maxX>0 && maxY>0 && maxBack==0,"unexpected model geometry");
        for(int level=0;level<GameWorld.NUM_LEVELS;level++) {
            w.loadLevel(level);
            for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
            for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
            for(int i=0;i<w.propCount;i++) {
                int id=w.propModelId[i];
                if(id!=GameWorld.MEDIEVAL_TABLE_MODEL && id!=GameWorld.FAN_SWITCH_MODEL && id!=GameWorld.PHANTOM_SWITCH_MODEL)continue;
                int sign=w.propAngle[i]==0?1:w.propAngle[i]==MathUtils.HALF_CIRCLE?-1:0;
                require(sign!=0,"diagonal or incorrect prop rotation");
                if(id==GameWorld.MEDIEVAL_TABLE_MODEL) {
                    require(verticalWall(w,w.propX[i]+sign*maxX*1792,w.propZ[i]),"table open side not against wall, level "+(level+1));
                    require(horizontalWall(w,w.propX[i],w.propZ[i]+sign*maxY*1792),"table open back not against wall, level "+(level+1));
                    tables++;
                } else {
                    require(horizontalWall(w,w.propX[i],w.propZ[i]+sign*maxBack*1792),"switch back not against wall, level "+(level+1));
                    switches++;
                }
                for(int j=0;j<w.propCount;j++)w.propActive[j]=j==i;
                w.playerBody.x=w.propX[i]+(id==GameWorld.MEDIEVAL_TABLE_MODEL ? -sign*(64<<16) : 0);
                w.playerBody.z=w.propZ[i]-sign*(64<<16);
                w.playerBody.rotation=MathUtils.fastAtan2(w.propX[i]-w.playerBody.x,w.propZ[i]-w.playerBody.z);
                for(int fast=0;fast<2;fast++) for(int shade=0;shade<2;shade++) {
                    PortalRenderer.setFastResolution(fast!=0);
                    w.polyRenderer.shadingMode=shade==0?PolyRenderer3D.SHADE_TEXTURE:PolyRenderer3D.SHADE_VERTEX_PAINT;
                    int[] before=render(w);w.propActive[i]=false;int[] after=render(w);w.propActive[i]=true;
                    require(diff(before,after)>15,"front not visible at level "+(level+1)+" model="+id+" fast="+fast);
                }
            }
        }
        require(tables==7 && switches==4,"incorrect prop count: tables="+tables+" switches="+switches);
        PortalRenderer.setFastResolution(false);
    }
    static void actualInteractions() {
        GameWorld w=new GameWorld();w.loadLevel(3);
        w.playerBody.x=c(16);w.playerBody.z=c(9);
        w.interactOrNextLevel();require(w.fanOn,"fan switch not accessible from inside room");
        w.loadLevel(11);
        int[] xs={19,24,24}, zs={10,10,17};
        for(int i=0;i<3;i++) {
            w.playerBody.x=c(xs[i]);w.playerBody.z=c(zs[i]);
            w.interactOrNextLevel();require(w.phantomSwitchCount==i+1,"phantom switch not accessible from inside arena");
        }
        require(w.phantomLightOn,"phantom trap did not activate");
    }
    public static void main(String[] args) {placementAndRender();actualInteractions();System.out.println("All seven open-sided tables and four switches against walls; fronts visible and switches accessible");}
}
