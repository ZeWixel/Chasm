package javax.microedition.lcdui;
/** Records viewport blits; drawing routines are intentionally no-ops. */
public class Graphics {
    public static final int HCENTER=1, VCENTER=2, LEFT=4, RIGHT=8, TOP=16, BOTTOM=32, BASELINE=64;
    public int[] lastWorldPixels;
    public int worldX, worldY, worldW, worldH, worldStride;
    public volatile int worldBlits;
    public volatile boolean paintedOnEventThread;
    private Font font=Font.getFont(0,0,0);
    public void setColor(int color) {}
    public void setFont(Font font) { this.font=font; }
    public Font getFont() { return font; }
    public void fillRect(int x,int y,int w,int h) {}
    public void drawRect(int x,int y,int w,int h) {}
    public void drawLine(int x,int y,int x2,int y2) {}
    public final java.util.Vector drawnStrings = new java.util.Vector();
    public void drawString(String s,int x,int y,int anchor) { drawnStrings.addElement(s); }
    public void drawImage(Image im,int x,int y,int anchor) {}
    public void setClip(int x,int y,int w,int h) {}
    public int getClipX() { return 0; }
    public int getClipY() { return 0; }
    public int getClipWidth() { return 240; }
    public int getClipHeight() { return 320; }
    public void drawRGB(int[] data,int offset,int stride,int x,int y,int w,int h,boolean alpha) {
        if (!alpha && data == chasm.PortalRenderer.screenBuffer) {
            lastWorldPixels=data; worldX=x; worldY=y; worldW=w; worldH=h; worldStride=stride;
            paintedOnEventThread=Display.testIsEventThread(); worldBlits++;
        }
    }
}
