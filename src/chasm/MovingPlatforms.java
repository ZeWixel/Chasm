package chasm;

import java.io.DataInputStream;
import java.io.InputStream;

/** Small deterministic ferries. The track stays in a single level-floor lava pool. */
final class MovingPlatforms {
    static final int MODEL = 47, TOP = 24 << 16, HALF = 32 << 16;
    private static final int MAX = 4, SPEED = 2, PAUSE = 24;
    final int[] slot = new int[MAX], ax = new int[MAX], az = new int[MAX];
    final int[] bx = new int[MAX], bz = new int[MAX], distance = new int[MAX];
    int count;

    static MovingPlatforms load(int level, GameWorld w) {
        InputStream in = MovingPlatforms.class.getResourceAsStream("/levels/platforms" + level + ".bin");
        if (in == null) return null;
        try {
            DataInputStream d = new DataInputStream(in);
            int n=d.readUnsignedByte();
            if (n>MAX || w.propCount+n>GameWorld.MAX_PROPS) throw new java.io.IOException("platform count");
            if (n==0) {d.close();return null;}
            MovingPlatforms p=new MovingPlatforms();
            for(int i=0;i<n;i++) {
                int x0=d.readShort(),z0=d.readShort(),x1=d.readShort(),z1=d.readShort();
                int dist=Math.abs(x1-x0)+Math.abs(z1-z0);
                if ((x0!=x1 && z0!=z1) || dist==0 || (dist%SPEED)!=0) throw new java.io.IOException("platform track");
                p.ax[i]=x0<<16;p.az[i]=z0<<16;p.bx[i]=x1<<16;p.bz[i]=z1<<16;p.distance[i]=dist;
                int s=w.propCount++;p.slot[i]=s;w.propModelId[s]=MODEL;w.propActive[s]=true;
                w.propX[s]=p.ax[i];w.propZ[s]=p.az[i];w.propHalfX[s]=w.propHalfZ[s]=0;
                w.propAngle[s]=0;w.propSector[s]=w.getSectorAtPoint(w.propX[s],w.propZ[s]);
            }
            p.count=n;d.close();return p;
        } catch(Exception e) {try {in.close();}catch(Exception ignored){} return null;}
    }

    boolean supports(GameWorld w) {
        for(int i=0;i<count;i++) {
            int s=slot[i];
            if (Math.abs(w.playerBody.x-w.propX[s])<=HALF && Math.abs(w.playerBody.z-w.propZ[s])<=HALF) {
                SectorData floor=w.getSectorDataAtPoint(w.playerBody.x,w.playerBody.z);
                if (floor!=null && floor.getSectorType()==104 && floor.floorHeight==0) return true;
            }
        }
        return false;
    }

    void tick(GameWorld w) {
        for(int i=0;i<count;i++) {
            int s=slot[i], oldX=w.propX[s], oldZ=w.propZ[s];
            boolean riding=w.jumpVel==0 && w.jumpOffset==TOP &&
                Math.abs(w.playerBody.x-oldX)<=HALF && Math.abs(w.playerBody.z-oldZ)<=HALF && supports(w);
            int travel=distance[i]/SPEED, cycle=2*(travel+PAUSE), t=w.levelTick%cycle;
            int pos;
            if(t<PAUSE) pos=0;
            else if(t<PAUSE+travel) pos=(t-PAUSE)*SPEED;
            else if(t<2*PAUSE+travel) pos=distance[i];
            else pos=distance[i]-(t-(2*PAUSE+travel))*SPEED;
            w.propX[s]=ax[i]+(bx[i]==ax[i]?0:(bx[i]>ax[i]?pos:-pos)<<16);
            w.propZ[s]=az[i]+(bz[i]==az[i]?0:(bz[i]>az[i]?pos:-pos)<<16);
            w.propSector[s]=w.getSectorAtPoint(w.propX[s],w.propZ[s]);
            if(riding) {
                // Track clearance is validated at build time. Keep the rider's
                // relative position so a stationary player really rides along.
                w.playerBody.x+=w.propX[s]-oldX;w.playerBody.z+=w.propZ[s]-oldZ;
            }
        }
    }

    static Model3D model() {
        Model3D m=new Model3D();m.vCount=8;m.tCount=12;m.fCount=1;
        m.frameVerts=new short[][]{{-32,-32,16, 32,-32,16, 32,32,16, -32,32,16,
                                     -32,-32,24, 32,-32,24, 32,32,24, -32,32,24}};
        int[] triangles={4,5,6,4,6,7, 0,2,1,0,3,2, 0,1,5,0,5,4,
                         1,2,6,1,6,5, 2,3,7,2,7,6, 3,0,4,3,4,7};
        int n=m.tCount;m.triV0=new byte[n];m.triV1=new byte[n];m.triV2=new byte[n];
        m.triGroup=new byte[n];m.triFlags=new byte[n];m.triNX=new byte[n];m.triNY=new byte[n];m.triNZ=new byte[n];
        m.triFlatRGB=new int[n];m.triVertRGB0=new int[n];m.triVertRGB1=new int[n];m.triVertRGB2=new int[n];
        m.triU=new byte[n*3];m.triV=new short[n*3];
        // Original F_0090 metal plate, converted to the indexed J2ME format.
        // Outside the material manifests because the deck is a polygon model.
        try {
            BMPLoader bmp=BMPLoader.loadBMP("/platform.bmp");
            if(bmp.width!=64 || bmp.height!=64) throw new java.io.IOException("platform texture size");
            m.texW=bmp.width;m.texH=bmp.height;m.texData=bmp.indices;m.texPalette=bmp.palette;
        } catch(Exception e) {
            // A missing optional asset must not prevent the renderer loading.
            m.texW=64;m.texH=64;m.texData=new byte[4096];m.texPalette=new int[]{0,0xff777771};
            for(int i=0;i<m.texData.length;i++)m.texData[i]=1;
        }
        for(int t=0;t<n;t++) {
            m.triV0[t]=(byte)triangles[t*3];m.triV1[t]=(byte)triangles[t*3+1];m.triV2[t]=(byte)triangles[t*3+2];
            m.triGroup[t]=(byte)255;m.triFlags[t]=1;
            int color=t<2?0xb6aa81:0x605a50;
            m.triFlatRGB[t]=m.triVertRGB0[t]=m.triVertRGB1[t]=m.triVertRGB2[t]=color;
            for(int j=0;j<3;j++) {
                int v=triangles[t*3+j]*3;
                m.triU[t*3+j]=(byte)(m.frameVerts[0][v]<0?0:63);
                m.triV[t*3+j]=(short)(m.frameVerts[0][v+1]<0?0:63);
            }
        }
        return m;
    }
}
