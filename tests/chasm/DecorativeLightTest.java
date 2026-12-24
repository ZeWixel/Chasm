package chasm;

/** Phantom-light props stay on boss encounter maps only, never on ordinary routes. */
public final class DecorativeLightTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static int c(int n){return ((n-7)*96+48)<<16;}
    static int prop(GameWorld w){
        for(int i=0;i<w.propCount;i++) if(w.propModelId[i]==GameWorld.PHANTOM_LIGHT_MODEL)return i;
        throw new AssertionError("luminous prop missing");
    }
    static int[] render(GameWorld w){int[] a=new int[PortalRenderer.SCREEN_BUFFER_SIZE];w.render3DView(a);return a;}
    static int difference(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
    static void face(GameWorld w,int x,int z,int p){
        w.playerBody.x=c(x);w.playerBody.z=c(z);
        w.playerBody.rotation=MathUtils.fastAtan2(w.propX[p]-w.playerBody.x,w.propZ[p]-w.playerBody.z);
        for(int i=0;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        for(int i=0;i<w.itemCount;i++)w.itemActive[i]=false;
        for(int i=0;i<w.propCount;i++)w.propActive[i]=i==p;
    }
    static void m04(){
        GameWorld w=new GameWorld();w.loadLevel(3);int p=prop(w);face(w,9,7,p);
        check(!w.phantomLightOn,"M04 static set dressing must not depend on the Phantom switch");
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            int[] lit=render(w);w.propActive[p]=false;int[] dark=render(w);w.propActive[p]=true;
            check(difference(lit,dark)>12,"M04 boss-room light is not visible fast="+fast);
        }
    }
    static void noPhantomLights(int level){
        GameWorld w=new GameWorld();w.loadLevel(level);
        for(int i=0;i<w.propCount;i++)
            check(w.propModelId[i]!=GameWorld.PHANTOM_LIGHT_MODEL,
                    "level " + (level+1) + " without the Phantom encounter has a Phantom light prop");
    }
    static void allOtherLevels(){
        for(int level=0;level<GameWorld.NUM_LEVELS;level++)
            if(level!=3 && level!=11) noPhantomLights(level);
    }
    static void m12(){
        GameWorld w=new GameWorld();w.loadLevel(11);int p=prop(w);face(w,19,11,p);
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            w.phantomLightOn=false;int[] closed=render(w);
            w.phantomLightOn=true;int[] open=render(w);
            check(difference(closed,open)>12,"Phantom trap lamp did not turn on fast="+fast);
            w.phantomLightOn=false;
        }
    }
    public static void main(String[] args){allOtherLevels();m04();m12();PortalRenderer.setFastResolution(false);System.out.println("Phantom light stays on boss maps M04/M12 and is absent from all other missions");}
}
