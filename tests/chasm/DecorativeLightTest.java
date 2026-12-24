package chasm;

/** Static luminous props decorate M04; the M12 trap light remains switch-gated. */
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
        check(!w.phantomLightOn,"M04 should not depend on the Phantom switch");
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            int[] lit=render(w);w.propActive[p]=false;int[] dark=render(w);w.propActive[p]=true;
            check(difference(lit,dark)>12,"M04 static lamp is not visible fast="+fast);
        }
    }
    static void m05(){
        GameWorld w=new GameWorld();w.loadLevel(4);int p=prop(w);face(w,20,4,p);
        check(!w.phantomLightOn,"M05 decorations should be independent of the Phantom switch");
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            int[] lit=render(w);w.propActive[p]=false;int[] dark=render(w);w.propActive[p]=true;
            check(difference(lit,dark)>12,"M05 tomb lamp is not visible fast="+fast);
        }
    }
    static void m06(){
        GameWorld w=new GameWorld();w.loadLevel(5);int p=prop(w);face(w,21,3,p);
        check(!w.phantomLightOn,"M06 decorations should be independent of the Phantom switch");
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            int[] lit=render(w);w.propActive[p]=false;int[] dark=render(w);w.propActive[p]=true;
            check(difference(lit,dark)>12,"M06 crypt lamp is not visible fast="+fast);
        }
    }
    static void m07(){
        GameWorld w=new GameWorld();w.loadLevel(6);int p=prop(w);face(w,5,3,p);
        check(!w.phantomLightOn,"M07 decorations should be independent of the Phantom switch");
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            int[] lit=render(w);w.propActive[p]=false;int[] dark=render(w);w.propActive[p]=true;
            check(difference(lit,dark)>12,"M07 burial lamp is not visible fast="+fast);
        }
    }
    static void m08(){
        GameWorld w=new GameWorld();w.loadLevel(7);int p=prop(w);face(w,14,10,p);
        check(!w.phantomLightOn,"M08 decorations should be independent of the Phantom switch");
        for(int fast=0;fast<2;fast++){
            PortalRenderer.setFastResolution(fast!=0);
            int[] lit=render(w);w.propActive[p]=false;int[] dark=render(w);w.propActive[p]=true;
            check(difference(lit,dark)>12,"M08 tomb lamp is not visible fast="+fast);
        }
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
    public static void main(String[] args){m04();m05();m06();m07();m08();m12();PortalRenderer.setFastResolution(false);System.out.println("M04-M08 luminous decorations and M12 switch-gated trap light render in both resolutions");}
}
