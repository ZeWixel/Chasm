package chasm;

import java.io.DataInputStream;
import java.lang.reflect.Field;

/** Exact world-space roof geometry: 45-degree slopes, four mitered corners, flat centre. */
public final class HipRoofGeometryTest {
    private static void require(boolean ok,String msg) { if(!ok) throw new AssertionError(msg); }
    private static boolean vertex(int[] face,int x,int h,int z) {
        for(int k=0;k<15;k+=5) if(face[k]==x && face[k+1]==h && face[k+2]==z) return true;
        return false;
    }
    private static long abs(long n) {return n<0?-n:n;}
    private static void checkRoof(int[][] faces,int count,int id,int x0,int z0,int x1,int z1,int rise) {
        long area2=0; int slopes=0,flat=0,soffits=0;
        int[] cornerCount=new int[4], cornerAxes=new int[4];
        int[] cx={x0,x1,x0,x1}, cz={z0,z0,z1,z1};
        int[] dx={1,-1,1,-1}, dz={1,1,-1,-1};
        for(int i=0;i<count;i++) {
            int[] f=faces[i];if(f[16]!=id)continue;
            if(f[15]==2) {
                for(int k=0;k<15;k+=5) require(f[k+1]==128,"soffit not at wall top");
                soffits++;continue;
            }
            require(f[15]==0,"obsolete gable or unexpected texture");
            for(int k=0;k<15;k+=5) {
                int x=f[k], h=f[k+1], z=f[k+2];
                require(x>=x0 && x<=x1 && z>=z0 && z<=z1,"roof slope outside walls");
                int d=Math.min(Math.min(x-x0,x1-x),Math.min(z-z0,z1-z));
                require(h==128+Math.min(rise,d),"slope does not begin at wall or reach correct height");
            }
            long xA=f[5]-f[0], hA=f[6]-f[1], zA=f[7]-f[2];
            long xB=f[10]-f[0],hB=f[11]-f[1],zB=f[12]-f[2];
            long nx=hA*zB-zA*hB, ny=zA*xB-xA*zB, nz=xA*hB-hA*xB;
            require(ny!=0,"degenerate roof panel"); area2+=abs(ny);
            int axis=0;
            if(nx==0 && nz==0) {
                require(f[1]==128+rise && f[6]==128+rise && f[11]==128+rise,"flat section not at roof top");
                flat++;
            } else {
                require((nz==0 && abs(nx)==abs(ny)) || (nx==0 && abs(nz)==abs(ny)),"roof slope is not 45 degrees");
                axis=nx!=0?1:2; slopes++;
            }
            for(int c=0;c<4;c++) {
                if(vertex(f,cx[c],128,cz[c]) && vertex(f,cx[c]+dx[c]*rise,128+rise,cz[c]+dz[c]*rise)) {
                    cornerCount[c]++;cornerAxes[c]|=axis;
                }
            }
        }
        require(slopes>8 && flat>0 && soffits>0,"missing slopes, flat top or eaves");
        require(area2==2L*(x1-x0)*(z1-z0),"roof surface has gap or overlap");
        for(int c=0;c<4;c++) require(cornerCount[c]==2 && cornerAxes[c]==3,"corner slopes do not meet on common diagonal");
    }
    public static void main(String[] args) throws Exception {
        Field faceField=RoofRenderer.class.getDeclaredField("faces");faceField.setAccessible(true);
        Field countField=RoofRenderer.class.getDeclaredField("faceCount");countField.setAccessible(true);
        GameWorld world=new GameWorld(); int checked=0;
        for(int level=9;level<=10;level++) {
            world.loadLevel(level-1);RoofRenderer roof=world.roofRenderer;
            require(roof!=null,"missing roof renderer");
            DataInputStream in=new DataInputStream(HipRoofGeometryTest.class.getResourceAsStream("/levels/roofs"+level+".bin"));
            int n=in.readUnsignedByte();require(n==(level==9?5:3),"missing buildings");
            int[][] faces=(int[][])faceField.get(roof);int count=countField.getInt(roof);
            for(int i=0;i<n;i++) {
                int x0=in.readShort(),z0=in.readShort(),x1=in.readShort(),z1=in.readShort();
                int eave=in.readShort(),rise=in.readShort();
                require(rise==64 && eave==12,"incorrect rise or overhang");
                checkRoof(faces,count,i,x0,z0,x1,z1,rise); checked++;
            }
            in.close();
        }
        require(checked==8,"wrong roof count");
        System.out.println("Eight roofs: exact 45-degree wall slopes, diagonal hip seams, flat centres and complete coverage OK");
    }
}
