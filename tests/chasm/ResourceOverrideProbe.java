package chasm;

/** Runs against a JAR whose PNGs were changed after packaging. */
public final class ResourceOverrideProbe {
    static void check(boolean ok, String m) { if (!ok) throw new AssertionError(m); }
    public static void main(String[] args) {
        PortalRenderer.setFastResolution(false);
        GameWorld w = new GameWorld();
        Model3D m = w.polyRenderer.getModel(0);
        check(m != null && m.texPalette != null, "PNG atlas not loaded (including >254 colours)");
        int index = m.texData[0] & 255;
        check(index != 0 && m.texPalette[index] == 0x04de33, "edited model atlas not used");
        UiAssets.ensureLoaded();
        check(UiAssets.iconAr != null && UiAssets.iconAr[0] == 0xff1234ef, "edited HUD PNG not used");
        int width=PortalRenderer.VIEWPORT_WIDTH, height=PortalRenderer.VIEWPORT_HEIGHT;
        int[] pixels=new int[width*height];
        for(int i=0;i<pixels.length;i++) pixels[i]=0xff000000;
        new WeaponSprites().draw(0, GameWorld.WEAPON_COOLDOWN[0], 0, false, 0, 0, pixels);
        boolean found=false; for(int i=0;i<pixels.length;i++) if(pixels[i]==0xff800000){found=true;break;}
        check(found, "edited semi-transparent weapon PNG not blended");
        Sector.resetClipArrays();
        for(int x=0;x<width;x++){Sector.floorClip[x]=0;Sector.ceilingClip[x]=(short)(height-1);}
        ImpactSprites.blood(width/2,height/2,20,pixels);
        check(pixels[(height/2)*width+width/2]==0xff00ff00, "edited blood PNG not used");
        System.out.println("Modified JAR PNGs used for weapon, effects, HUD and model atlas");
    }
}
