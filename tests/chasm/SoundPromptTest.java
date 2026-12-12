package chasm;

import java.lang.reflect.Field;

/** Startup sound choice, saved defaults, mute semantics, and map label/keys. */
public final class SoundPromptTest {
    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }
    static int track(SoundManager s) throws Exception {
        Field f = SoundManager.class.getDeclaredField("currentMusicTrack"); f.setAccessible(true);
        return f.getInt(s);
    }
    static void prompt(boolean fast) throws Exception {
        PortalRenderer.setFastResolution(fast);
        SoundManager sound = new SoundManager(null);
        ChasmCanvas c = new ChasmCanvas(null, sound);
        check(c.screenState == ChasmCanvas.SCREEN_SOUND_PROMPT && track(sound) == -1, "not initially waiting silently");
        c.startLoop(); c.stopLoop();
        Field t=ChasmCanvas.class.getDeclaredField("gameThread"); t.setAccessible(true); ((Thread)t.get(c)).join(2000);
        check(c.screenState == ChasmCanvas.SCREEN_SOUND_PROMPT && track(sound) == -1, "music began before answer");
        c.keyPressed('8'); check(track(sound)==-1 && c.screenState==ChasmCanvas.SCREEN_SOUND_PROMPT, "selection started music");
        c.keyPressed('5');
        check(c.screenState==ChasmCanvas.SCREEN_MAIN_MENU && !sound.musicEnabled && !sound.sfxEnabled && track(sound)==0, "no must mute both and enter menu");
        sound.setMusicEnabled(true); check(sound.musicEnabled && track(sound)==0, "music cannot be enabled later");
        sound.musicEnabled=false; sound.sfxEnabled=false;
        c.keyPressed('5'); c.keyPressed('4'); check(c.getSelectedStartLevel()==15, "map left wrap");
        check(c.mapMenuLabel().indexOf("4/6")<0 && c.mapMenuLabel().indexOf("16.")>=0, "map label contains controls or lacks number");
        c.keyPressed('6'); check(c.getSelectedStartLevel()==0, "map right wrap");
        c.screenState=ChasmCanvas.SCREEN_SOUND_PROMPT; c.setSoundPromptDefault(false); c.keyPressed('5');
        check(!sound.musicEnabled && !sound.sfxEnabled, "saved silent answer not selected");
        c.screenState=ChasmCanvas.SCREEN_SOUND_PROMPT; c.keyPressed('4'); c.keyPressed('5');
        check(sound.musicEnabled && sound.sfxEnabled && c.screenState==ChasmCanvas.SCREEN_MAIN_MENU, "yes must enable both");
        c.screenState=ChasmCanvas.SCREEN_SOUND_PROMPT; c.keyPressed(-7);
        check(!sound.musicEnabled && !sound.sfxEnabled, "right softkey should mute");
        c.screenState=ChasmCanvas.SCREEN_SOUND_PROMPT; c.keyPressed(-6);
        check(sound.musicEnabled && sound.sfxEnabled, "left softkey should enable");
        sound.sfxEnabled=false;
    }
    static void savedChoice() throws Exception {
        SoundManager sound = new SoundManager(null);
        ChasmMIDlet midlet = new ChasmMIDlet();
        ChasmCanvas canvas = new ChasmCanvas(midlet, sound);
        Field cf = ChasmMIDlet.class.getDeclaredField("canvas"); cf.setAccessible(true); cf.set(midlet, canvas);
        Field sf = ChasmMIDlet.class.getDeclaredField("sound"); sf.setAccessible(true); sf.set(midlet, sound);
        canvas.keyPressed('6'); canvas.keyPressed('5');
        byte[] muted = midlet.encodeSettings();
        check(muted[2] == 0 && muted[3] == 0, "muted choice missing from save payload");
        canvas.screenState = ChasmCanvas.SCREEN_SOUND_PROMPT; canvas.keyPressed('4'); canvas.keyPressed('5');
        byte[] audible = midlet.encodeSettings();
        check(audible[2] == 1 && audible[3] == 1, "enabled choice missing from save payload");
        sound.sfxEnabled = false;
    }
    public static void main(String[] args)throws Exception {
        Localization.setLanguage(Localization.ENGLISH);
        check(Localization.tr("ENABLE SOUND?").equals("ENABLE SOUND?"), "English question");
        Localization.setLanguage(Localization.UKRAINIAN);
        check(Localization.tr("ENABLE SOUND?").equals("УВІМКНУТИ ЗВУК?") && Localization.tr("YES").equals("ТАК") && Localization.tr("NO").equals("НІ"), "Ukrainian question");
        prompt(false); prompt(true); savedChoice(); PortalRenderer.setFastResolution(false); Localization.setLanguage(Localization.ENGLISH);
        System.out.println("Startup sound prompt and silent startup, choices, softkeys and map controls OK");
    }
}
