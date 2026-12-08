package chasm;
import javax.microedition.lcdui.Graphics;
import java.lang.reflect.Field;
public class MenuNavigationTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static boolean value(ChasmCanvas c,String name)throws Exception{Field f=ChasmCanvas.class.getDeclaredField(name);f.setAccessible(true);return f.getBoolean(c);}
 public static void main(String[]a)throws Exception {
  ChasmCanvas c=new ChasmCanvas(null,new SoundManager(null));c.keyPressed('5');
  c.keyPressed('5');check(c.screenState==ChasmCanvas.SCREEN_PLAY_MENU,"Play submenu");
  Graphics g=new Graphics();
  for(int i=0;i<16;i++) { c.renderToGraphics(g); c.keyPressed('6');check(c.getSelectedStartLevel()==(i+1)%16,"map navigation"); }
  Field previews=ChasmCanvas.class.getDeclaredField("episodePreviews");previews.setAccessible(true);
  Object[] images=(Object[])previews.get(c);for(int i=0;i<4;i++)check(images[i]!=null,"episode image "+i);
  c.keyPressed('4');check(c.getSelectedStartLevel()==15,"map wraps backwards");
  c.keyPressed('8');c.keyPressed('5');check(c.screenState==ChasmCanvas.SCREEN_BRIEFING && c.getWorld().currentLevel==15,"start selected mission");
  c.keyPressed('5');c.keyPressed(-7);check(c.screenState==ChasmCanvas.SCREEN_PAUSED,"pause");
  c.keyPressed('8');c.keyPressed('8');c.keyPressed('5');check(c.getWorld().devMode,"developer mode");
  check(!value(c,"devTiming") && !value(c,"devGeometry") && !value(c,"devStatus") && !value(c,"devAngle") && !value(c,"devModel"),"compact defaults");
  java.lang.reflect.Method bar=ChasmCanvas.class.getDeclaredMethod("drawDevBar",Graphics.class,javax.microedition.lcdui.Font.class);bar.setAccessible(true);
  Graphics compact=new Graphics();bar.invoke(c,compact,javax.microedition.lcdui.Font.getFont(0,0,0));
  check(compact.drawnStrings.size()==2 && ((String)compact.drawnStrings.elementAt(0)).startsWith("X:") && ((String)compact.drawnStrings.elementAt(1)).startsWith("FPS:"),"default diagnostic bar");
  c.keyPressed('8');c.keyPressed('5');check(c.screenState==ChasmCanvas.SCREEN_DEV_OPTIONS,"developer submenu");
  c.renderToGraphics(g);c.keyPressed('8');c.keyPressed('8');c.keyPressed('5');check(value(c,"devTiming"),"optional timings");
  Graphics expanded=new Graphics();bar.invoke(c,expanded,javax.microedition.lcdui.Font.getFont(0,0,0));check(expanded.drawnStrings.size()==3 && ((String)expanded.drawnStrings.elementAt(2)).startsWith("L:"),"optional timing bar");
  c.keyPressed('9');check(c.screenState==ChasmCanvas.SCREEN_PAUSED,"back from dev options");
  c.keyPressed('2');c.keyPressed('5');check(!c.getWorld().devMode,"turn developer mode off");
  c.keyPressed('8');c.keyPressed('5');check(c.screenState==ChasmCanvas.SCREEN_PLAYING && c.getWorld().levelCompleted,"skip remains reachable");
  System.out.println("Play/mission preview navigation and optional developer diagnostics OK");
 }
}
