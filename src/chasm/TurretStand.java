package chasm;

/** A fixed metal pedestal for the original TT_TOWER gun head (world units). */
final class TurretStand {
    static final int HEIGHT = 32 << 16;

    static Model3D model() {
        Model3D m = new Model3D();
        m.vCount=8; m.tCount=12; m.fCount=1;
        // A broad foot tapers to a narrow mounting plate, as in the reference.
        m.frameVerts=new short[][]{{-34,-28,0, 34,-28,0, 34,28,0, -34,28,0,
                                   -17,-16,32, 17,-16,32, 17,16,32, -17,16,32}};
        int[] triangles={4,5,6,4,6,7, 0,2,1,0,3,2, 0,1,5,0,5,4,
                         1,2,6,1,6,5, 2,3,7,2,7,6, 3,0,4,3,4,7};
        int n=m.tCount;
        m.triV0=new byte[n];m.triV1=new byte[n];m.triV2=new byte[n];
        m.triGroup=new byte[n];m.triFlags=new byte[n];m.triNX=new byte[n];m.triNY=new byte[n];m.triNZ=new byte[n];
        m.triFlatRGB=new int[n];m.triVertRGB0=new int[n];m.triVertRGB1=new int[n];m.triVertRGB2=new int[n];
        m.triU=new byte[n*3];m.triV=new short[n*3];
        try {
            BMPLoader bmp=BMPLoader.loadBMP("/platform.bmp");
            if(bmp.width!=64 || bmp.height!=64) throw new java.io.IOException("pedestal texture size");
            m.texW=64;m.texH=64;m.texData=bmp.indices;m.texPalette=bmp.palette;
        } catch(Exception e) {
            m.texW=64;m.texH=64;m.texData=new byte[4096];m.texPalette=new int[]{0,0xff555950};
            for(int i=0;i<m.texData.length;i++)m.texData[i]=1;
        }
        for(int t=0;t<n;t++) {
            m.triV0[t]=(byte)triangles[t*3];m.triV1[t]=(byte)triangles[t*3+1];m.triV2[t]=(byte)triangles[t*3+2];
            m.triGroup[t]=(byte)255;m.triFlags[t]=1;
            m.triFlatRGB[t]=m.triVertRGB0[t]=m.triVertRGB1[t]=m.triVertRGB2[t]=0x77786a;
            for(int j=0;j<3;j++) {
                int v=triangles[t*3+j]*3;
                // Side UVs run vertically; top UVs follow the horizontal plane.
                m.triU[t*3+j]=(byte)(m.frameVerts[0][v]<0?0:63);
                m.triV[t*3+j]=(short)(t<2 ? (m.frameVerts[0][v+1]<0?0:63)
                                                : (m.frameVerts[0][v+2]==0?63:0));
                if(t==6 || t==7 || t==10 || t==11) m.triU[t*3+j]=(byte)(m.frameVerts[0][v+1]<0?0:63);
            }
        }
        return m;
    }
}
