package chasm;

import java.util.Arrays;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Graphics;

/** Native-size landscape/portrait rendering, Canvas input and queued LCDUI frames. */
public final class CanvasDisplayTest {
    static void check(boolean ok,String msg) { if(!ok) throw new AssertionError(msg); }
    static void paint(final ChasmCanvas c, final Graphics g) {
        Display.testRunOnEventThread(new Runnable() { public void run() { c.paint(g); } });
    }
    static void compareWeapon(boolean fast, int w, int h) {
        PortalRenderer.setFastResolution(fast);
        int bw=PortalRenderer.VIEWPORT_WIDTH, bh=PortalRenderer.VIEWPORT_HEIGHT;
        WeaponSprites sprites=new WeaponSprites();
        int[] original=new int[bw*bh]; sprites.draw(0,5,0,false,0,0,original);
        PortalRenderer.setViewport(w,h,fast);
        int[] actual=new int[w*h]; sprites.draw(0,5,0,false,0,0,actual);
        int dx=(w-bw)/2, dy=h-bh, visible=0;
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int sx=x-dx, sy=y-dy;
            int expected=sx>=0 && sx<bw && sy>=0 && sy<bh ? original[sy*bw+sx] : 0;
            check(actual[y*w+x]==expected,"weapon shifted/stretched " + w + "x" + h);
            if(actual[y*w+x]!=0) visible++;
        }
        check(visible>10,"weapon invisible at " + w + "x" + h);
        for (int slot=0;slot<6;slot++) {
            int[] weapon=new int[w*h]; sprites.draw(slot,GameWorld.WEAPON_COOLDOWN[slot],0,false,0,0,weapon);
            int count=0;for(int v:weapon)if(v!=0)count++;
            check(count>10,"weapon " + slot + " invisible at " + w + "x" + h);
            int[] muzzle=new int[w*h]; ImpactSprites.muzzle(slot,0,0,muzzle);
            count=0;for(int v:muzzle)if(v!=0)count++;
            check(count>8,"muzzle " + slot + " invisible at " + w + "x" + h);
        }
    }
    static void dimensions(ChasmCanvas c, Graphics g, int sw, int sh, boolean fast) {
        ((Canvas)c).testSetSize(sw,sh); c.setFastProfile(fast); c.screenState=ChasmCanvas.SCREEN_PLAYING;
        paint(c,g);
        int hud=30; // test font height 12: max(16,12)+12+2
        int viewH=sh-hud, w=fast?sw/2:sw, h=fast?viewH/2:viewH;
        check(PortalRenderer.VIEWPORT_WIDTH==w && PortalRenderer.VIEWPORT_HEIGHT==h,"renderer dimensions");
        check(PortalRenderer.screenBuffer.length==w*h,"one native framebuffer");
        check(g.lastWorldPixels==PortalRenderer.screenBuffer && g.worldStride==w && g.worldW==w && g.worldH==h,"not a direct blit");
        check(g.worldX==(sw-w)/2 && g.worldY==(viewH-h)/2,"viewport not centered");
        check(g.paintedOnEventThread,"paint outside event thread");
        for(int level=0;level<16;level++) {
            c.getWorld().loadLevel(level);
            Arrays.fill(PortalRenderer.screenBuffer,0x12345678);
            c.getWorld().render3DView(PortalRenderer.screenBuffer);
            boolean changed=false;for(int v:PortalRenderer.screenBuffer)if(v!=0x12345678){changed=true;break;}
            check(changed,"empty rendered level " + level);
        }
    }
    public static void main(String[] args) throws Exception {
        check(ChasmCanvas.class.getSuperclass()==Canvas.class,"not ordinary Canvas");
        for(java.lang.reflect.Field f:ChasmCanvas.class.getDeclaredFields())
            check(!f.getName().equals("scaledBuf") && !f.getName().startsWith("scaleXMap") && !f.getName().startsWith("scaleYRow"),"scaling buffer still present");
        ChasmMIDlet midlet=new ChasmMIDlet();
        ChasmCanvas c=new ChasmCanvas(midlet,null); Graphics g=Display.testGraphics;
        dimensions(c,g,240,320,false); dimensions(c,g,320,240,false);
        dimensions(c,g,176,208,false); dimensions(c,g,319,239,false);
        dimensions(c,g,241,321,false); dimensions(c,g,240,320,true);
        dimensions(c,g,320,240,true); dimensions(c,g,319,239,true); dimensions(c,g,176,208,true);
        dimensions(c,g,240,320,false); // restoration after repeated resizes
        compareWeapon(false,320,210); compareWeapon(true,160,105);
        compareWeapon(false,176,178); compareWeapon(true,88,89);
        c.screenState=ChasmCanvas.SCREEN_PLAYING;
        final int x=c.getWorld().playerBody.x, z=c.getWorld().playerBody.z;
        c.keyPressed('2');
        java.lang.reflect.Method update=ChasmCanvas.class.getDeclaredMethod("updateLogic");update.setAccessible(true);update.invoke(c);
        check(x!=c.getWorld().playerBody.x || z!=c.getWorld().playerBody.z,"held movement broken");
        c.keyReleased('2');
        c.keyPressed('4');c.hideNotify();
        java.lang.reflect.Field left=ChasmCanvas.class.getDeclaredField("kLeft");left.setAccessible(true);check(!left.getBoolean(c),"held key stuck after hide");
        ((Canvas)c).testSetSize(320,240);c.setFastProfile(false);int before=g.worldBlits, calls=Display.serialCalls;
        c.startLoop();
        long deadline=System.currentTimeMillis()+5000;
        while(g.worldBlits<before+3 && System.currentTimeMillis()<deadline) Thread.sleep(10);
        c.stopLoop();
        java.lang.reflect.Field thread=ChasmCanvas.class.getDeclaredField("gameThread");thread.setAccessible(true);((Thread)thread.get(c)).join(2000);
        check(!((Thread)thread.get(c)).isAlive(),"loop failed to stop");
        check(g.worldBlits>=before+3 && Display.serialCalls>calls && g.paintedOnEventThread,"serial event/paint not running");
        PortalRenderer.setFastResolution(false);
        System.out.println("Canvas: native portrait/landscape 1:1 blits, fast mode, 16 maps, input and serial paint OK");
    }
}
