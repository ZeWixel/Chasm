package chasm;

import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** The displayed HUD icon is the editable PNG, not the old binary pack. */
public final class HudIconTest {
    public static void main(String[] args) throws Exception {
        BufferedImage image = ImageIO.read(HudIconTest.class.getResourceAsStream("/open/graphics/hud/armor.png"));
        UiAssets.ensureLoaded();
        if (image == null || image.getWidth() != 16 || image.getHeight() != 16 || UiAssets.iconAr == null || UiAssets.iconAr.length != 256)
            throw new AssertionError("armour PNG missing");
        for (int y=0;y<16;y++) for(int x=0;x<16;x++)
            if (UiAssets.iconAr[y*16+x] != image.getRGB(x,y)) throw new AssertionError("armour pixel " + x + "," + y);
        System.out.println("HUD armour icon loaded from editable PNG OK");
    }
}
