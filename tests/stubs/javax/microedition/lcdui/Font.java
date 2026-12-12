package javax.microedition.lcdui;
public final class Font {
    public static final int FACE_SYSTEM=0, STYLE_BOLD=1, STYLE_PLAIN=0, SIZE_SMALL=8, SIZE_MEDIUM=0;
    private static final Font INSTANCE=new Font();
    public static Font getFont(int face,int style,int size) { return INSTANCE; }
    public int getHeight() { return 12; }
    public int stringWidth(String text) { return text.length()*6; }
}
