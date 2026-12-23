package javax.microedition.lcdui;

/** Desktop-only Canvas mock; no GameCanvas framebuffer. */
public abstract class Canvas extends Displayable {
    public static final int UP=1, LEFT=2, RIGHT=5, DOWN=6, FIRE=8;
    public static final int KEY_NUM0=48, KEY_NUM1=49, KEY_NUM2=50, KEY_NUM3=51,
        KEY_NUM4=52, KEY_NUM5=53, KEY_NUM6=54, KEY_NUM7=55, KEY_NUM8=56, KEY_NUM9=57,
        KEY_STAR=42, KEY_POUND=35;
    private int width=240, height=320;
    private boolean pending;
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void testSetSize(int w, int h) { width=w; height=h; sizeChanged(w,h); }
    public void setFullScreenMode(boolean full) {}
    public int getGameAction(int code) { return 0; }
    public final synchronized void repaint() { pending=true; }
    public final synchronized void repaint(int x,int y,int w,int h) { pending=true; }
    public final void serviceRepaints() {
        synchronized(this) { if (!pending) return; pending=false; }
        Display.testRunOnEventThread(new Runnable() { public void run() { paint(Display.testGraphics); } });
    }
    protected void sizeChanged(int w,int h) {}
    protected void keyPressed(int code) {}
    protected void keyReleased(int code) {}
    protected void hideNotify() {}
    protected abstract void paint(Graphics g);
}
