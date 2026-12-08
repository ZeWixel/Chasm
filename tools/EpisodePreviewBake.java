package chasm;
import java.awt.image.BufferedImage;import javax.imageio.ImageIO;import java.io.File;
public final class EpisodePreviewBake {
 static int c(int n){return ((n-7)*96+48)<<16;}
 public static void main(String[]a)throws Exception {
  int[][] scenes={{0,2,14,6,11},{4,4,5,3,4},{8,10,11,9,10},{12,21,16,24,11}};
  for(int j=0;j<4;j++){
   GameWorld w=new GameWorld();w.loadLevel(scenes[j][0]);for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
   for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
   w.playerBody.x=c(scenes[j][1]);w.playerBody.z=c(scenes[j][2]);w.playerBody.rotation=MathUtils.fastAtan2(c(scenes[j][3])-w.playerBody.x,c(scenes[j][4])-w.playerBody.z);
   PortalRenderer.setFastResolution(false);int[] buf=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(buf);
   BufferedImage img=new BufferedImage(160,104,BufferedImage.TYPE_INT_RGB);
   for(int y=0;y<104;y++)for(int x=0;x<160;x++)img.setRGB(x,y,buf[(y+55)*PortalRenderer.VIEWPORT_WIDTH+x+40]);
   ImageIO.write(img,"png",new File("res/episodes/episode"+(j+1)+".png"));
  }
 }
}
