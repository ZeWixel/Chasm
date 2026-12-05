package chasm;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

/** Language, saved settings, map controls, classic stats and optional model texturing. */
public final class LanguageDifficultyTest {
    static void check(boolean v, String msg) { if (!v) throw new AssertionError(msg); }
    static void field(Object o,String n,Object v)throws Exception { Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,v); }
    static void languages() {
        Localization.setLanguage(Localization.ENGLISH);
        check(Localization.tr("START MISSION").equals("START MISSION"),"English default");
        for(int i=0;i<16;i++) check(Localization.briefing(i)==GameWorld.LEVEL_BRIEFINGS[i],"English briefing");
        Localization.setLanguage(Localization.UKRAINIAN);
        check(Localization.tr("START MISSION").equals("ПОЧАТИ МІСІЮ"),"Ukrainian menu");
        check(Localization.tr("GOT GREEN CARD").equals("ОТРИМАНО: ЗЕЛЕНА КАРТКА"),"pickup translation");
        check(Localization.tr("MONG: HEAD SEVERED!").equals("МОНГ: ГОЛОВУ ВІДІРВАНО!"),"combat translation");
        for(int i=0;i<16;i++) check(Localization.briefing(i).length==4 && !Localization.briefing(i)[1].equals(GameWorld.LEVEL_BRIEFINGS[i][1]),"briefing " + i);
        check(GameWorld.levelDisplayName(15).indexOf("РЕАЛЬНОСТІ") >= 0,"level title");
        Localization.setLanguage(Localization.ENGLISH);
        check(GameWorld.levelDisplayName(15).indexOf("BEYOND REALITY") >= 0,"switch back");
    }
    static void controlsAndSettings() throws Exception {
        SoundManager sound=new SoundManager(null); ChasmMIDlet midlet=new ChasmMIDlet();
        ChasmCanvas canvas=new ChasmCanvas(null,sound);field(midlet,"canvas",canvas);field(midlet,"sound",sound);
        canvas.keyPressed('6'); canvas.keyPressed('5'); // skip the startup prompt silently
        canvas.keyPressed('8'); canvas.keyPressed('4'); check(canvas.getSelectedStartLevel()==15,"left wrap");
        canvas.keyPressed('6'); check(canvas.getSelectedStartLevel()==0,"right wrap");
        canvas.keyPressed('6'); check(canvas.getSelectedStartLevel()==1 && canvas.getWorld().currentLevel==1,"right selects map");
        canvas.keyPressed('5'); check(canvas.getSelectedStartLevel()==1,"fire should not change map");
        canvas.keyPressed('8'); canvas.keyPressed('5'); check(canvas.screenState==ChasmCanvas.SCREEN_OPTIONS,"open options");
        for(int i=0;i<3;i++) canvas.keyPressed('8'); canvas.keyPressed('6');
        check(canvas.getWorld().enemyBehavior==GameWorld.ENEMY_AGGRESSIVE,"difficulty option");
        for(int i=0;i<3;i++) canvas.keyPressed('8'); canvas.keyPressed('5');
        check(canvas.getRenderer3D().perspectiveCorrect,"perspective option");
        canvas.keyPressed('8'); canvas.keyPressed('5'); check(Localization.getLanguage()==Localization.UKRAINIAN,"language option");
        byte[] data=midlet.encodeSettings();
        canvas.getWorld().setDifficulty(GameWorld.ENEMY_SIMPLE); canvas.getRenderer3D().perspectiveCorrect=false;
        Localization.setLanguage(Localization.ENGLISH); canvas.setSelectedStartLevel(0);
        midlet.applySettings(data);
        check(Localization.getLanguage()==1 && canvas.getRenderer3D().perspectiveCorrect && canvas.getSelectedStartLevel()==1 && canvas.getWorld().enemyBehavior==1,"settings round trip");
        midlet.applySettings(new byte[]{0,0,1,1,0,0,0,0});
        check(Localization.getLanguage()==0 && !canvas.getRenderer3D().perspectiveCorrect && canvas.getWorld().enemyBehavior==0,"legacy defaults");
        sound.sfxEnabled=false;
    }
    static void difficulty() {
        GameWorld w=new GameWorld();w.loadLevel(0);
        check(w.enemyBehavior==0 && w.monsterMaxHealth(0)==70 && w.monsterAttackDamage(0, 0)==6,"easy defaults");
        int m=0; int old=w.monMaxHP[m];w.monHP[m]=old/2;
        w.setDifficulty(GameWorld.ENEMY_AGGRESSIVE);
        check(w.monMaxHP[m]==w.monsterMaxHealth(w.monType[m]) && w.monHP[m] >= w.monMaxHP[m]/2,"health rescale");
        int[] hp={100,140,50,120,150,100,260,100,220,230,230,8000,200,6000,6000};
        int[] dmg={16,10,15,20,100,20,42,25,40,45,45,100,90,10,25};
        for(int i=0;i<hp.length;i++)check(w.monsterMaxHealth(i)==hp[i] && w.monsterAttackDamage(i, 100<<16)==dmg[i],"classic stats " + i);
        w.loadLevel(0);m=0;for(int i=1;i<w.monCount;i++)w.monState[i]=GameWorld.MSTATE_INACTIVE;
        w.monType[m]=0;w.monState[m]=GameWorld.MSTATE_ATTACK;w.monStateTick[m]=2;
        w.playerBody.x=w.monX[m];w.playerBody.z=w.monZ[m]-(10<<16);w.health=200;w.armor=0;w.updateTick();
        check(w.health==185,"classic melee should apply original mong kick damage, got " + w.health);
        w.monState[m]=GameWorld.MSTATE_ATTACK; w.monStateTick[m]=2;
        w.playerBody.z=w.monZ[m]-(100<<16); w.health=200; w.updateTick();
        check(w.health==184,"classic ranged attack should apply original mong gun damage, got " + w.health);
        w.setDifficulty(GameWorld.ENEMY_SIMPLE);w.loadLevel(0);check(w.monMaxHP[0]==GameWorld.MONSTER_MAX_HP[w.monType[0]],"easy reset");
    }
    static void difficultyBoss() throws Exception {
        GameWorld w=TimeJudgeTest.setup(GameWorld.ENEMY_SIMPLE);
        int boss=TimeJudgeTest.boss(w),heart=TimeJudgeTest.heart(w);
        w.damageMonster(boss,10000);
        Field f=GameWorld.class.getDeclaredField("propHP"); f.setAccessible(true);
        int[] hp=(int[])f.get(w); hp[heart]=120;
        w.setDifficulty(GameWorld.ENEMY_AGGRESSIVE);
        check(w.monHP[boss]==3000 && w.monMaxHP[boss]==6000 && hp[heart]==150 && w.judgeStunTicks>0,"classic stun/heart rescale");
        w.setDifficulty(GameWorld.ENEMY_SIMPLE);
        check(w.monHP[boss]==300 && hp[heart]==120 && w.judgeStunTicks>0,"easy stun/heart rescale");
    }
    static void perspective(boolean fast) {
        PortalRenderer.setFastResolution(fast);Sector.resetClipArrays();
        int width=PortalRenderer.VIEWPORT_WIDTH,height=PortalRenderer.VIEWPORT_HEIGHT;
        int[] out=new int[width*height],pal=new int[256];byte[] tex=new byte[64];
        for(int i=0;i<64;i++){tex[i]=(byte)(i+1);pal[i+1]=(i+1)<<16;}
        Arrays.fill(out,0x12345678);
        PolyRenderer3D.fillPerspectiveTexture(0,0,100,0,0,40,0,400,63,0,0,40,100,0,0,tex,1,pal,256,0,0,false,false,out);
        check(out[10*width+10]==0xff050000,"perspective interpolation " + Integer.toHexString(out[10*width+10]));
        Arrays.fill(out,0x12345678);for(int x=0;x<width;x++){Sector.floorClip[x]=0;Sector.ceilingClip[x]=0;}
        PolyRenderer3D.fillPerspectiveTexture(0,0,100,0,0,40,0,400,63,0,0,40,100,0,0,tex,1,pal,256,0,0,false,true,out);
        check(out[10*width+10]==0x12345678,"portal clipping");
        tex[4]=0;Arrays.fill(out,0x12345678);
        PolyRenderer3D.fillPerspectiveTexture(0,0,100,0,0,40,0,400,63,0,0,40,100,0,0,tex,1,pal,256,0,0,true,false,out);
        check(out[10*width+10]==0x12345678,"transparent texel");
    }
    static void integratedPerspective(boolean fast) {
        PortalRenderer.setFastResolution(fast);
        GameWorld w=TimeJudgeTest.setup(GameWorld.ENEMY_SIMPLE);
        int boss=TimeJudgeTest.boss(w);
        TimeJudgeTest.aim(w,w.monX[boss],w.monZ[boss]);
        w.polyRenderer.perspectiveCorrect=false; w.render3DView(PortalRenderer.screenBuffer);
        int[] affine=(int[])PortalRenderer.screenBuffer.clone();
        w.polyRenderer.perspectiveCorrect=true; w.render3DView(PortalRenderer.screenBuffer);
        check(TimeJudgeTest.diff(affine,PortalRenderer.screenBuffer)>10,"perspective mode did not affect real models");
        w.polyRenderer.perspectiveCorrect=false; w.render3DView(PortalRenderer.screenBuffer);
        check(Arrays.equals(affine,PortalRenderer.screenBuffer),"affine did not restore after toggle");
    }
    public static void main(String[] args)throws Exception {
        languages();controlsAndSettings();difficulty();difficultyBoss();perspective(false);perspective(true);
        integratedPerspective(false);integratedPerspective(true);PortalRenderer.setFastResolution(false);
        check(!new GameWorld().polyRenderer.perspectiveCorrect,"affine should be default");
        System.out.println("Language, settings, map controls, classic damage and perspective texturing OK");
    }
}
