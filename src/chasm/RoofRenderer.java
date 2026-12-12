package chasm;

import java.io.DataInputStream;
import java.io.InputStream;

/**
 * Outdoor roof layer for the authored campaign. Roofs sit entirely above the
 * 128-unit ceiling plane. They are drawn into a transparent backdrop, which
 * PortalRenderer samples ONLY where the BSP draws sky. Thus solid walls,
 * indoor ceilings and closed doors still own their pixels; the roofs do not
 * add collision or modify the portal graph.
 *
 * This deliberately does not solve arbitrary intersecting geometry above the
 * sky plane: the authored roofs must not overlap taller outdoor walls/models.
 */
final class RoofRenderer {
    private static final int BASE = 128;
    private static final int NEAR = 6;
    private static final int MAX_ROOFS = 16;
    private static final int MAX_FACES = 768;
    // Each vertex is x, height, z, u, v, all in integer world/texel units.
    private final int[][] faces = new int[MAX_FACES][];
    private final int[] order = new int[MAX_FACES];
    private final int[] depths = new int[MAX_FACES];
    private int faceCount;
    private int currentRoofId;
    int roofFilter = -1; // test hook: isolate one roof without changing world geometry
    private final int[][] in = new int[3][5];
    private final int[][] clipped = new int[4][5];
    private byte[][] tex = new byte[3][];
    private int[][] pal = new int[3][];
    private int[] backdrop;
    boolean enabled = true; // package-private switch for renderer regression tests

    static RoofRenderer load(int level, GameWorld world) {
        InputStream is = RoofRenderer.class.getResourceAsStream("/levels/roofs" + level + ".bin");
        if (is == null) return null;
        try {
            DataInputStream dis = new DataInputStream(is);
            int count = dis.readUnsignedByte();
            if (count == 0) { dis.close(); return null; }
            if (count > MAX_ROOFS) throw new java.io.IOException("too many roofs");
            RoofRenderer r = new RoofRenderer();
            for (int i=0;i<count;i++) {
                int x0=dis.readShort(), z0=dis.readShort(), x1=dis.readShort(), z1=dis.readShort();
                int eave=dis.readShort(), rise=dis.readShort();
                if (x0>=x1 || z0>=z1 || eave<0 || eave>24 || rise<16 || rise>BASE/2
                        || x1-x0<2*rise || z1-z0<2*rise)
                    throw new java.io.IOException("invalid roof");
                r.currentRoofId=i;
                r.addRoof(x0,z0,x1,z1,eave,rise);
            }
            dis.close();
            r.loadTexture(0, LevelLoader.getTexture((byte)24));
            r.loadTexture(2, LevelLoader.getTexture((byte)1));
            for(int i=0;i<world.sectors.length;i++) {
                SectorData sector=world.sectors[i];
                if((sector.floorTextureId & 255)==5 && sector.floorTexture!=null) {
                    Sprite wood=sector.floorTexture;
                    r.tex[2]=wood.pixelData;
                    r.pal[2]=new int[256];
                    for(int j=0;j<16;j++) r.pal[2][j]=0xFF000000 | wood.colorPalettes[8][j];
                    r.pal[2][0]=0xFF604020;
                    break;
                }
            }
            return r;
        } catch (Exception ex) {
            try { is.close(); } catch (Exception ignored) {}
            return null;
        }
    }

    private void loadTexture(int index, Texture t) {
        byte[] pixels = new byte[64*64];
        for(int y=0;y<64;y++) for(int x=0;x<64;x++) {
            int tx = x*t.width/64, ty = y*t.height/64;
            int packed = t.getPixelRowFast(tx)[ty] & 255;
            pixels[y*64+x]=(byte)(((tx&1)==0 ? packed>>4 : packed)&15);
        }
        int[] colors=new int[256];
        for(int i=0;i<16;i++) colors[i]=0xFF000000 | t.colorPalettes[8][i];
        colors[0]=0xFF604020;
        tex[index]=pixels; pal[index]=colors;
    }

    private void tri(int texture, int x0,int h0,int z0,int u0,int v0,
                     int x1,int h1,int z1,int u1,int v1,
                     int x2,int h2,int z2,int u2,int v2) {
        if(faceCount==MAX_FACES) throw new IllegalArgumentException("roof too large");
        int[] f=new int[17];
        faces[faceCount++]=f;
        f[0]=x0;f[1]=h0;f[2]=z0;f[3]=u0;f[4]=v0;
        f[5]=x1;f[6]=h1;f[7]=z1;f[8]=u1;f[9]=v1;
        f[10]=x2;f[11]=h2;f[12]=z2;f[13]=u2;f[14]=v2;f[15]=texture;f[16]=currentRoofId;
    }
    /** One rectangular shingle panel, preserving the same UV phase per panel. */
    private void roofQuad(int ax,int ah,int az, int bx,int bh,int bz,
                          int cx,int ch,int cz, int dx,int dh,int dz) {
        tri(0,ax,ah,az,0,0, bx,bh,bz,63,0, cx,ch,cz,63,63);
        tri(0,ax,ah,az,0,0, cx,ch,cz,63,63, dx,dh,dz,0,63);
    }

    /** Two separately oriented triangular slopes share the diagonal hip edge. */
    private void corner(int x,int z,int dx,int dz,int rise) {
        int xi=x+dx*rise, zi=z+dz*rise, high=BASE+rise;
        // The two low edges lie on the two walls; the high corner lies
        // rise units in from both. Their shared diagonal is exactly coincident.
        tri(0,x,BASE,z,0,0, xi,BASE,z,63,0, xi,high,zi,63,63);
        tri(0,x,BASE,z,0,0, xi,high,zi,63,63, x,BASE,zi,0,63);
    }

    private void addRoof(int x0,int z0,int x1,int z1,int eave,int rise) {
        int high=BASE+rise;
        int innerX0=x0+rise, innerX1=x1-rise;
        int innerZ0=z0+rise, innerZ1=z1-rise;
        int nx=(innerX1-innerX0+95)/96;
        int nz=(innerZ1-innerZ0+95)/96;

        // Four 45-degree slopes begin on the respective wall, not at a
        // central ridge. A horizontal move of 'rise' raises them by 'rise'.
        for(int i=0;i<nx;i++) {
            int xa=innerX0+(innerX1-innerX0)*i/nx;
            int xb=innerX0+(innerX1-innerX0)*(i+1)/nx;
            roofQuad(xa,BASE,z0, xb,BASE,z0, xb,high,innerZ0, xa,high,innerZ0);
            roofQuad(xa,BASE,z1, xa,high,innerZ1, xb,high,innerZ1, xb,BASE,z1);
        }
        for(int i=0;i<nz;i++) {
            int za=innerZ0+(innerZ1-innerZ0)*i/nz;
            int zb=innerZ0+(innerZ1-innerZ0)*(i+1)/nz;
            roofQuad(x0,BASE,za, x0,BASE,zb, innerX0,high,zb, innerX0,high,za);
            roofQuad(x1,BASE,za, innerX1,high,za, innerX1,high,zb, x1,BASE,zb);
        }
        // Corner pieces: two triangles per corner, meeting on a diagonal hip.
        corner(x0,z0,1,1,rise); corner(x1,z0,-1,1,rise);
        corner(x0,z1,1,-1,rise); corner(x1,z1,-1,-1,rise);

        // The user chose a low roof: the centre stays flat rather than making
        // 45-degree slopes continue upwards to an excessively tall ridge.
        for(int iz=0;iz<nz;iz++) {
            int za=innerZ0+(innerZ1-innerZ0)*iz/nz;
            int zb=innerZ0+(innerZ1-innerZ0)*(iz+1)/nz;
            for(int ix=0;ix<nx;ix++) {
                int xa=innerX0+(innerX1-innerX0)*ix/nx;
                int xb=innerX0+(innerX1-innerX0)*(ix+1)/nx;
                roofQuad(xa,high,za, xb,high,za, xb,high,zb, xa,high,zb);
            }
        }
        // Flat wooden soffits project beyond the wall. They remain separate
        // from ceilings and do not shift the low end of the 45-degree slope.
        if(eave>0) {
            int start=z0-eave, end=z1+eave;
            int n=(end-start+95)/96;
            for(int i=0;i<n;i++) {
                int za=start+(end-start)*i/n, zb=start+(end-start)*(i+1)/n;
                soffit(x0-eave,x0,za,zb); soffit(x1,x1+eave,za,zb);
            }
            n=(x1-x0+95)/96;
            for(int i=0;i<n;i++) {
                int xa=x0+(x1-x0)*i/n, xb=x0+(x1-x0)*(i+1)/n;
                soffit(xa,xb,start,z0); soffit(xa,xb,z1,end);
            }
        }
    }

    private void soffit(int x0,int x1,int z0,int z1) {
        tri(2,x0,BASE,z0,0,0,x1,BASE,z0,63,0,x1,BASE,z1,63,63);
        tri(2,x0,BASE,z0,0,0,x1,BASE,z1,63,63,x0,BASE,z1,0,63);
    }

    int[] render(int cameraXFP,int cameraHFP,int cameraZFP,int sin,int cos) {
        if(!enabled) return null;
        int size=PortalRenderer.SCREEN_BUFFER_SIZE;
        if(backdrop==null || backdrop.length!=size) backdrop=new int[size];
        else for(int i=0;i<size;i++) backdrop[i]=0;
        int cx=cameraXFP>>16, ch=cameraHFP>>16, cz=cameraZFP>>16;
        // Sort triangles far to near. Their authored roofs do not intersect.
        for(int i=0;i<faceCount;i++) {
            int[] f=faces[i];
            int x=(f[0]+f[5]+f[10])/3-cx, z=(f[2]+f[7]+f[12])/3-cz;
            int depth=(int)(((long)sin*x+(long)cos*z)>>16);
            int j=i;
            while(j>0 && depths[j-1]<depth) {depths[j]=depths[j-1];order[j]=order[j-1];j--;}
            depths[j]=depth;order[j]=i;
        }
        for(int i=0;i<faceCount;i++) {
            int[] face=faces[order[i]];
            if(roofFilter<0 || face[16]==roofFilter) drawFace(face,cx,ch,cz,sin,cos);
        }
        return backdrop;
    }

    private void drawFace(int[] f,int cx,int ch,int cz,int sin,int cos) {
        for(int i=0;i<3;i++) {
            int k=i*5, x=f[k]-cx, z=f[k+2]-cz;
            in[i][0]=(int)(((long)cos*x-(long)sin*z)>>16);
            in[i][1]=ch-f[k+1];
            in[i][2]=(int)(((long)sin*x+(long)cos*z)>>16);
            in[i][3]=f[k+3]; in[i][4]=f[k+4];
        }
        // Clip against the near plane before projection; simply clamping z
        // makes huge triangles smear across the sky near the house wall.
        int n=0;
        for(int i=0;i<3;i++) {
            int[] a=in[i], b=in[(i+1)%3];
            boolean ain=a[2]>=NEAR, bin=b[2]>=NEAR;
            if(ain) {for(int k=0;k<5;k++) clipped[n][k]=a[k]; n++;}
            if(ain!=bin) {
                long t=((long)(NEAR-a[2])<<16)/(b[2]-a[2]);
                for(int k=0;k<5;k++) clipped[n][k]=a[k]+(int)(((long)(b[k]-a[k])*t)>>16);
                clipped[n][2]=NEAR; n++;
            }
        }
        if(n<3) return;
        int type=f[15];
        for(int i=1;i<n-1;i++) raster(clipped[0],clipped[i],clipped[i+1],type);
    }
    private void raster(int[] a,int[] b,int[] c,int texture) {
        int w=PortalRenderer.HALF_VIEWPORT_WIDTH, h=PortalRenderer.HALF_VIEWPORT_HEIGHT;
        int ax=w+(int)((long)a[0]*w/a[2]), ay=h+(int)((long)a[1]*w/a[2]);
        int bx=w+(int)((long)b[0]*w/b[2]), by=h+(int)((long)b[1]*w/b[2]);
        int cx=w+(int)((long)c[0]*w/c[2]), cy=h+(int)((long)c[1]*w/c[2]);
        if((ax<0 && bx<0 && cx<0) || (ax>PortalRenderer.MAX_VIEWPORT_X && bx>PortalRenderer.MAX_VIEWPORT_X)
                || (ay<0 && by<0 && cy<0) || (ay>PortalRenderer.MAX_VIEWPORT_Y && by>PortalRenderer.MAX_VIEWPORT_Y)) return;
        PolyRenderer3D.fillTriangleTexturedCached(ax,ay,a[3],a[4],bx,by,b[3],b[4],cx,cy,c[3],c[4],
                tex[texture],64,pal[texture],256,0x604020,0,false,backdrop,pal[texture]);
    }
}
