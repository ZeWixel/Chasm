package chasm;

import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;

/**
 * Main Canvas, Input Handler, HUD, BSP-Portal Automap, and Game Loop for
 * Chasm: The Rift (J2ME Edition).
 *
 * Uses CovertOps3D-RE's PortalRenderer for C3D2/C3B world geometry and
 * PolyRenderer3D (software 3D polygon renderer without a Z-buffer) for
 * multi-part dismemberable .CAR enemies, detached limbs, and .3O weapons/items.
 */
public final class ChasmCanvas extends Canvas implements Runnable {
    public static final int SCREEN_MAIN_MENU = 0;
    public static final int SCREEN_BRIEFING  = 1;
    public static final int SCREEN_PLAYING   = 2;
    public static final int SCREEN_PAUSED    = 3;
    public static final int SCREEN_CONTROLS  = 4;
    public static final int SCREEN_VICTORY   = 5;
    public static final int SCREEN_OPTIONS   = 6;
    public static final int SCREEN_SOUND_PROMPT = 7;
    public static final int SCREEN_PLAY_MENU = 8;
    public static final int SCREEN_DEV_OPTIONS = 9;

    // Nokia S60 & Sony Ericsson softkey keycodes
    private static final int KEY_SOFT_LEFT1  = -6;
    private static final int KEY_SOFT_RIGHT1 = -7;
    private static final int KEY_SOFT_LEFT2  = -21;
    private static final int KEY_SOFT_RIGHT2 = -22;
    private static final int KEY_SE_BACK     = -11;

    private static final String[] SHADE_TAGS = { "VC", "FL", "FV", "TX" };

    private final ChasmMIDlet midlet;
    private final Display display;
    private final SoundManager sound;
    private final GameWorld world;

    private volatile boolean running = false;
    private Thread gameThread;

    public int screenState = SCREEN_SOUND_PROMPT;
    private boolean soundPromptYes = true;
    private int menuCursor = 0;
    private int playCursor = 0, devCursor = 0;
    private boolean devAngle, devStatus, devTiming, devGeometry, devModel;
    private Image[] episodePreviews = new Image[4];
    private int pauseCursor = 0;
    private static final int PAUSE_ITEMS = 6;
    private int optionsCursor = 0;
    private static final int OPTIONS_ITEMS = 8;
    private int optionsReturnScreen = SCREEN_MAIN_MENU;
    private int selectedStartLevel = 0; // 0..15
    private Image generalPortrait, scientistPortrait;
    private boolean portraitsLoaded;
    private boolean showAutomap = false;

    private int scrW = 240;
    private int scrH = 320;
    private int hudH = 32;
    private int viewW = 240;
    private int viewH = 288;

    // Held keypad flags for simultaneous multi-key movement on Nokia S60 & Sony Ericsson
    private boolean kUp, kDown, kLeft, kRight, kStrafeL, kStrafeR, kFire;
    private int fpsDisplay = 25;
    private int frameCounter = 0;
    private long fpsTimer = 0L;
    private volatile boolean fastProfile;
    private boolean appliedFastProfile;
    private int previousShade = PolyRenderer3D.SHADE_VERTEX_PAINT;
    private int frameRenderMs, frameBlitMs, frameLogicMs;
    private long sumLogic, sumRender, sumBlit, sumPaintWait;
    private long sumVertex, sumGeometry, sumEntities, sumScans, sumBuckets, sumModelWork;
    private int scanSamples, modelSampleFrames;
    private int sumLeaves, sumWalls, sumModels, profileFrames;
    private int avgLogic, avgRender, avgBlit, avgPaintWait, avgLeaves, avgWalls, avgModels;
    private int avgVertex, avgGeometry, avgEntities, avgScan;
    private int avgModelWork = -1;

    public boolean isFastProfile() { return fastProfile; }
    public int getPreviousShade() { return previousShade; }
    public void setPreviousShade(int shade) { previousShade = shade & 3; }
    public void setFastProfile(boolean fast) {
        if (fast == fastProfile) return;
        fastProfile = fast;
        if (fast) {
            previousShade = world.polyRenderer.shadingMode;
            world.polyRenderer.shadingMode = PolyRenderer3D.SHADE_FLAT;
        } else {
            world.polyRenderer.shadingMode = previousShade;
        }
    }
    public void setFlatSurfaces(boolean flat) { PortalRenderer.flatSurfaces = flat; }

    private void applyResolution() {
        int w = fastProfile ? Math.max(2, viewW / 2) : viewW;
        int h = fastProfile ? Math.max(2, viewH / 2) : viewH;
        PortalRenderer.setViewport(w, h, fastProfile);
        appliedFastProfile = fastProfile;
    }

    public ChasmCanvas(ChasmMIDlet midlet, SoundManager sound) {
        super();
        setFullScreenMode(true);
        this.midlet = midlet;
        this.display = midlet == null ? null : Display.getDisplay(midlet);
        this.sound = sound;
        this.world = new GameWorld();
        this.world.loadLevel(0);
    }

    public PolyRenderer3D getRenderer3D() {
        return world.polyRenderer;
    }

    public GameWorld getWorld() {
        return world;
    }

    public void setSelectedStartLevel(int lvl) {
        if (lvl >= 0 && lvl < GameWorld.NUM_LEVELS) {
            selectedStartLevel = lvl;
        }
    }

    public int getSelectedStartLevel() {
        return selectedStartLevel;
    }

    public void startLoop() {
        if (running) return;
        running = true;
        // The menu theme must not start before the startup sound choice.
        gameThread = new Thread(this);
        gameThread.start();
    }

    public void stopLoop() {
        running = false;
        synchronized (frameLock) { frameLock.notifyAll(); }
    }

    private void ensureBuffers() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0) w = 240;
        if (h <= 0) h = 320;
        // The status bar is two rows: 16 px icons on top and one text line below.
        // Size it from the real font height, otherwise the weapon name (and the
        // key/enemy line) is clipped by the screen edge on S60 devices.
        Font hudFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        int hudFontH = hudFont.getHeight();
        int wantedHudH = Math.max(16, hudFontH) + hudFontH + 2;
        if (wantedHudH < 24) wantedHudH = 24;
        if (w != scrW || h != scrH || wantedHudH != hudH) {
            scrW = w;
            scrH = h;
            hudH = wantedHudH;
            viewW = w;
            viewH = Math.max(2, h - hudH);
        }
    }

    // A single queued callback serializes simulation with key events and paint.
    // The timer thread never touches the world, and waits before posting again.
    private final Object frameLock = new Object();
    private boolean framePending;
    private final Runnable frameTask = new Runnable() {
        public void run() {
            try {
                if (running) {
                    ensureBuffers();
                    applyResolution();
                    boolean sample = screenState == SCREEN_PLAYING && world.devMode && (devTiming || devGeometry || devModel);
                    PortalRenderer.profiling = sample;
                    frameRenderMs = frameBlitMs = frameLogicMs = 0;
                    long start = sample ? System.currentTimeMillis() : 0;
                    updateLogic();
                    if (sample) frameLogicMs = (int)(System.currentTimeMillis() - start);
                    repaint();
                }
            } catch (Throwable t) {
                // Keep the loop alive on devices with incomplete LCDUI support.
            } finally {
                synchronized (frameLock) { framePending = false; frameLock.notifyAll(); }
            }
        }
    };

    public void run() {
        fpsTimer = System.currentTimeMillis();
        while (running) {
            long frameStart = System.currentTimeMillis();
            try {
                synchronized (frameLock) {
                    framePending = true;
                    if (display != null) display.callSerially(frameTask);
                    else frameTask.run(); // headless tests only
                    while (framePending && running) frameLock.wait();
                }
                if (!running) break;
                // Wait outside the UI thread: paint and input stay serialized,
                // and no next simulation step can race the current paint.
                long beforePaint = System.currentTimeMillis();
                serviceRepaints();
                if (PortalRenderer.profiling && screenState == SCREEN_PLAYING) {
                    sumLogic += frameLogicMs;
                    sumRender += frameRenderMs; sumBlit += frameBlitMs;
                    sumVertex += PortalRenderer.profileVertexMs;
                    sumGeometry += PortalRenderer.profileGeometryMs;
                    sumEntities += PortalRenderer.profileEntitiesMs;
                    sumScans += PortalRenderer.profileScanMs;
                    sumBuckets += PortalRenderer.profileBucketMs;
                    scanSamples += PortalRenderer.profileScanSamples;
                    if (PortalRenderer.profileModelSample) {
                        sumModelWork += PortalRenderer.profileModelMs;
                        modelSampleFrames++;
                    }
                    sumPaintWait += System.currentTimeMillis() - beforePaint;
                    sumLeaves += PortalRenderer.profileLeaves;
                    sumWalls += PortalRenderer.profileWalls;
                    sumModels += PortalRenderer.profileModels;
                    profileFrames++;
                }
            } catch (Throwable t) {
                // Avoid stopping the game on a transient display error.
            }

            frameCounter++;
            long now = System.currentTimeMillis();
            if (now - fpsTimer >= 1000L) {
                fpsDisplay = (int) ((frameCounter * 1000L) / (now - fpsTimer));
                if (profileFrames > 0) {
                    avgLogic = (int)(sumLogic / profileFrames);
                    avgRender = (int)(sumRender / profileFrames);
                    avgBlit = (int)(sumBlit / profileFrames);
                    avgPaintWait = (int)(sumPaintWait / profileFrames);
                    avgLeaves = sumLeaves / profileFrames;
                    avgWalls = sumWalls / profileFrames;
                    avgModels = sumModels / profileFrames;
                    avgVertex = (int)(sumVertex / profileFrames);
                    avgGeometry = (int)(sumGeometry / profileFrames);
                    avgEntities = (int)(sumEntities / profileFrames);
                    avgScan = (int)(sumBuckets / profileFrames);
                    if (scanSamples > 0) avgScan += (int)(sumScans * sumLeaves / ((long)scanSamples * profileFrames));
                    avgModelWork = modelSampleFrames > 0 ? (int)(sumModelWork / modelSampleFrames) : -1;
                }
                profileFrames = sumLeaves = sumWalls = sumModels = 0;
                sumLogic = sumRender = sumBlit = sumPaintWait = 0;
                sumVertex = sumGeometry = sumEntities = sumScans = sumBuckets = sumModelWork = 0;
                scanSamples = modelSampleFrames = 0;
                frameCounter = 0;
                fpsTimer = now;
            }

            long sleepMs = 36L - (System.currentTimeMillis() - frameStart);
            if (sleepMs < 0L) sleepMs = 0L;
            try { Thread.sleep(sleepMs); } catch (InterruptedException ie) {}
        }
    }

    private void updateLogic() {
        if (screenState == SCREEN_MAIN_MENU || screenState == SCREEN_OPTIONS && optionsReturnScreen == SCREEN_MAIN_MENU) {
            // Gently pan camera in background portal preview (also in main-menu OPTIONS)
            world.playerBody.rotation = MathUtils.wrapAngle(world.playerBody.rotation + 900);
            world.levelTick++;
            return;
        }

        if (screenState == SCREEN_OPTIONS || screenState == SCREEN_PAUSED
                || screenState == SCREEN_CONTROLS || screenState == SCREEN_BRIEFING
                || screenState == SCREEN_VICTORY) {
            return;
        }

        if (screenState != SCREEN_PLAYING) {
            return;
        }

        int forwardFP = 0;
        int strafeFP = 0;
        int turnDelta = 0;

        int moveSpeed = 7 << 16;
        int strafeSpeed = 6 << 16;
        int turnSpeed = 7200;

        if (kUp) forwardFP += moveSpeed;
        if (kDown) forwardFP -= moveSpeed;
        if (kLeft) turnDelta -= turnSpeed;
        if (kRight) turnDelta += turnSpeed;
        if (kStrafeL) strafeFP -= strafeSpeed;
        if (kStrafeR) strafeFP += strafeSpeed;

        world.movePlayer(forwardFP, strafeFP, turnDelta);

        if (kFire) {
            if (world.gameOver) {
                kFire = false;
                world.resetInventory();
                world.loadLevel(world.currentLevel);
                return;
            }
            world.fireWeapon();
        }

        world.updateTick();

        if (world.levelCompleted) {
            world.levelCompleted = false;
            if (world.currentLevel + 1 < GameWorld.NUM_LEVELS) {
                selectedStartLevel = world.currentLevel + 1;
                world.loadLevel(selectedStartLevel);
                if (midlet != null) midlet.saveSettings();
                screenState = SCREEN_BRIEFING;
                if (sound != null) sound.playMusic(musicTrackForLevel(selectedStartLevel));
            } else {
                screenState = SCREEN_VICTORY;
                if (sound != null) sound.playMusic(0);
            }
        }
    }

    protected void paint(Graphics g) {
        ensureBuffers();
        applyResolution();
        renderToGraphics(g);
    }

    public void renderToGraphics(Graphics g) {
        ensureBuffers();
        switch (screenState) {
            case SCREEN_SOUND_PROMPT:
                drawSoundPrompt(g);
                break;
            case SCREEN_MAIN_MENU:
                drawMainMenu(g);
                break;
            case SCREEN_PLAY_MENU:
                drawPlayMenu(g);
                break;
            case SCREEN_DEV_OPTIONS:
                drawDevOptions(g);
                break;
            case SCREEN_BRIEFING:
                drawBriefingScreen(g);
                break;
            case SCREEN_PLAYING:
                drawPlayingView(g);
                break;
            case SCREEN_PAUSED:
                drawPlayingView(g);
                drawPauseOverlay(g);
                break;
            case SCREEN_OPTIONS:
                if (optionsReturnScreen == SCREEN_PAUSED) {
                    drawPlayingView(g);
                    // dim slightly for pause options
                    g.setColor(0x101410);
                    // semi overlay is handled inside drawOptionsScreen but we keep underlying view
                }
                drawOptionsScreen(g);
                break;
            case SCREEN_CONTROLS:
                drawControlsScreen(g);
                break;
            case SCREEN_VICTORY:
                drawVictoryScreen(g);
                break;
        }
    }

    private void blitViewport(Graphics g) {
        int w = PortalRenderer.VIEWPORT_WIDTH, h = PortalRenderer.VIEWPORT_HEIGHT;
        int x = (viewW - w) / 2, y = (viewH - h) / 2;
        if (w != viewW || h != viewH) {
            g.setColor(0);
            g.fillRect(0, 0, viewW, viewH);
        }
        g.drawRGB(PortalRenderer.screenBuffer, 0, w, x, y, w, h, false);
    }

    /**
     * Renders one monster model at a time, cycling through the roster, into a framed
     * window. Uses the painter's-algorithm model path into the viewport buffer and
     * copies only the window rectangle to the screen.
     */
    private void drawEnemyPreviewWindow(Graphics g, int x, int y, int w, int h) {
        int[] buf = PortalRenderer.screenBuffer;
        int vw = PortalRenderer.VIEWPORT_WIDTH;
        int vh = PortalRenderer.VIEWPORT_HEIGHT;
        g.setColor(0x101410);
        g.fillRect(x, y, w, h);
        if (buf == null || world.polyRenderer == null) return;
        // Keep the preview centred when the 3D buffer is smaller than its frame.
        if (w > vw) { x += (w - vw) / 2; w = vw; }
        if (h > vh) { y += (h - vh) / 2; h = vh; }

        int t = world.levelTick;
        int slot = (t / 96) % GameWorld.MONSTER_NAMES.length;
        Model3D model = world.polyRenderer.getModel(GameWorld.monsterModelId(slot));

        // Clear the window rectangle in the viewport buffer (centred, same stride).
        int bx = (vw - w) >> 1;
        int by = (vh - h) >> 1;
        int bg = 0xFF101410;
        for (int row = by; row < by + h; row++) {
            int o = row * vw + bx;
            for (int c = 0; c < w; c++) {
                buf[o + c] = bg;
            }
        }

        if (model != null && model.fCount > 0) {
            // Only walk animation (frames 2..4) — do not cycle death/pain frames
            int step = (t >> 2) % 3;
            int fA = 2 + step;
            int fB = 2 + ((step + 1) % 3);
            int interp = (t & 3) << 6;
            // Clamp if model has fewer frames than expected (e.g. some have 8 not 10)
            if (model.fCount <= 4) {
                // Fallback to any frame loop if walk frames missing
                fA = (t >> 2) % model.fCount;
                fB = (fA + 1) % model.fCount;
            }
            // Undo the camera yaw so the monster turns on its own axis, not with the menu pan.
            int spin = MathUtils.wrapAngle(t * 700 + world.playerBody.rotation);
            // Камера на том же уровне что и у игрока в игре (PLAYER_HEIGHT_OFFSET=40)
            int distFP, scaleFP, camH;
            int playerCamH = GameWorld.PLAYER_HEIGHT_OFFSET << 16; // 40<<16 = 2621440, как в GameWorld.render3DView
            if (h >= 130) { // scrH >=320, winH=132
                distFP = 78 << 16; scaleFP = 2000; camH = playerCamH;
            } else if (h >= 100) { // scrH >=280, winH=104
                distFP = 84 << 16; scaleFP = 1850; camH = playerCamH;
            } else if (h >= 70) { // scrH >=240, winH=78
                distFP = 90 << 16; scaleFP = 1500; camH = playerCamH;
            } else { // small screens
                distFP = 96 << 16; scaleFP = 1200; camH = playerCamH;
            }
            // Прозрачность врагов как в PNG (индексы 0/255) — в игре должна быть видна
            world.polyRenderer.setTransparentHoles(true);
            world.polyRenderer.renderWorldModel(
                    model,
                    0, 0, distFP,
                    spin,
                    fA, fB, interp,
                    0xFF,
                    scaleFP,
                    0, camH, 0,
                    0, 65536,
                    236, 0,
                    false, buf);
            world.polyRenderer.setTransparentHoles(false);
        }

        g.drawRGB(buf, by * vw + bx, vw, x, y, w, h, false);
        g.setColor(0x7A8B68);
        g.drawRect(x, y, w - 1, h - 1);

        Font nameFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(nameFont);
        g.setColor(0xFFE066);
        g.drawString(fitText(Localization.tr(GameWorld.MONSTER_NAMES[slot]), nameFont, scrW - 16), x + (w >> 1), y + h + 2, Graphics.TOP | Graphics.HCENTER);
    }

    /** Use the previously saved preference as the highlighted startup answer. */
    void setSoundPromptDefault(boolean enabled) { soundPromptYes = enabled; }

    private void finishSoundPrompt(boolean enabled) {
        if (sound != null) {
            sound.musicEnabled = enabled;
            sound.sfxEnabled = enabled;
            // playMusic also records track zero when muted, so enabling it later
            // in Options starts the menu music as expected.
            sound.playMusic(0);
        }
        screenState = SCREEN_MAIN_MENU;
        if (midlet != null) midlet.saveSettings();
    }

    private void drawSoundPrompt(Graphics g) {
        g.setColor(0x101410);
        g.fillRect(0, 0, scrW, scrH);
        int boxW = scrW - 20;
        int boxH = Math.min(112, scrH - 16);
        int boxX = 10, boxY = (scrH - boxH) / 2;
        g.setColor(0x9A7B38);
        g.drawRect(boxX, boxY, boxW - 1, boxH - 1);
        Font bold = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        g.setFont(bold);
        g.setColor(0xFFCC44);
        g.drawString(fitText(Localization.tr("ENABLE SOUND?"), bold, boxW - 12),
                scrW / 2, boxY + 12, Graphics.TOP | Graphics.HCENTER);
        int rowY = boxY + boxH / 2 - bold.getHeight() / 2;
        int cellW = (boxW - 30) / 2;
        for (int i = 0; i < 2; i++) {
            int left = boxX + 10 + i * (cellW + 10);
            boolean selected = i == 0 ? soundPromptYes : !soundPromptYes;
            if (selected) {
                g.setColor(0x3A2C14);
                g.fillRect(left, rowY - 3, cellW, bold.getHeight() + 6);
                g.setColor(0xFFE066);
                g.drawRect(left, rowY - 3, cellW - 1, bold.getHeight() + 5);
            } else g.setColor(0xC8C4B4);
            g.drawString(Localization.tr(i == 0 ? "YES" : "NO"),
                    left + cellW / 2, rowY, Graphics.TOP | Graphics.HCENTER);
        }
        g.setFont(small);
        g.setColor(0xD0D8C8);
        g.drawString(fitText(Localization.tr("4/6 SELECT   5 CONFIRM"), small, boxW - 12),
                scrW / 2, boxY + boxH - small.getHeight() - 8, Graphics.TOP | Graphics.HCENTER);
    }

    String mapMenuLabel() {
        return Localization.tr(TextTable.get("MENU_MAP_PREFIX", "MAP: ")) + GameWorld.levelDisplayName(selectedStartLevel);
    }

    private void drawMainMenu(Graphics g) {
        UiAssets.ensureLoaded();

        // First-build menu look: tiled M_TILE1 background, LOADING.CEL logo, option list.
        if (UiAssets.tile != null && UiAssets.tileW > 0) {
            for (int y = 0; y < scrH; y += UiAssets.tileH) {
                for (int x = 0; x < scrW; x += UiAssets.tileW) {
                    g.drawRGB(UiAssets.tile, 0, UiAssets.tileW, x, y, UiAssets.tileW, UiAssets.tileH, true);
                }
            }
        } else {
            g.setColor(0x121412);
            g.fillRect(0, 0, scrW, scrH);
        }

        // Live enemy window: slightly reduced per request, still ~2x zoom
        int winH, winW;
        if (scrH >= 320) {
            winH = 132; // reduced from 148 per user
        } else if (scrH >= 280) {
            winH = 104; // reduced from 118
        } else if (scrH >= 240) {
            winH = 78; // reduced from 88
        } else {
            winH = 54; // reduced from 60
        }
        winW = (winH * 4) / 3;
        int winX = (scrW - winW) >> 1;

        String[] items = {
            Localization.tr("PLAY"),
            Localization.tr(TextTable.get("MENU_OPTIONS", "OPTIONS")),
            Localization.tr(TextTable.get("MENU_CONTROLS", "CONTROLS & HELP")),
            Localization.tr(TextTable.get("MENU_EXIT", "EXIT GAME"))
        };
        int boxW = scrW - 20;
        int boxH = items.length * 22 + 14;
        int boxX = 10;

        // Center combined block but lift preview up slightly to increase gap to menu
        int gap = 22;
        int totalH = winH + gap + boxH;
        int centeredTop = (scrH - totalH) >> 1;
        if (centeredTop < 4) centeredTop = 4;
        int topY = centeredTop - 6;
        if (topY < 4) topY = 4;
        drawEnemyPreviewWindow(g, winX, topY, winW, winH);
        int boxY = topY + winH + gap;

        g.setColor(0x101410);
        g.fillRect(boxX, boxY, boxW, boxH);
        g.setColor(0x9A7B38);
        g.drawRect(boxX, boxY, boxW - 1, boxH - 1);
        g.setColor(0x52401C);
        g.drawRect(boxX + 2, boxY + 2, boxW - 5, boxH - 5);

        Font smallFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(smallFont);
        int listY = boxY + 7;
        for (int i = 0; i < items.length; i++) {
            int iy = listY + i * 22;
            String label = fitText(items[i], smallFont, boxW - 24);
            if (i == menuCursor) {
                g.setColor(0x3A2C14);
                g.fillRect(boxX + 8, iy - 2, boxW - 16, 19);
                g.setColor(0xFFE066);
                g.drawRect(boxX + 8, iy - 2, boxW - 17, 18);
                g.drawString(label, scrW >> 1, iy, Graphics.TOP | Graphics.HCENTER);
            } else {
                g.setColor(0xC8C4B4);
                g.drawString(label, scrW >> 1, iy, Graphics.TOP | Graphics.HCENTER);
            }
        }
    }

    /** Static, pre-rendered in-game episode views. No world reload while browsing. */
    private void drawPlayMenu(Graphics g) {
        g.setColor(0x121412); g.fillRect(0,0,scrW,scrH);
        UiAssets.ensureLoaded();
        if (UiAssets.tile != null && UiAssets.tileW > 0)
            for (int y=0;y<scrH;y+=UiAssets.tileH) for (int x=0;x<scrW;x+=UiAssets.tileW)
                g.drawRGB(UiAssets.tile,0,UiAssets.tileW,x,y,UiAssets.tileW,UiAssets.tileH,true);
        int ep=selectedStartLevel/4;
        try { if (episodePreviews[ep]==null) episodePreviews[ep]=Image.createImage("/episodes/episode"+(ep+1)+".png"); }
        catch (Exception ignored) {} catch (OutOfMemoryError ignored) {}
        Image img=episodePreviews[ep];
        int iy=Math.max(8,(scrH-210)/2);
        if(img!=null) {
            int saveX=g.getClipX(),saveY=g.getClipY(),saveW=g.getClipWidth(),saveH=g.getClipHeight();
            g.setClip(8,iy,scrW-16,Math.min(110,scrH-16));
            g.drawImage(img,scrW/2,iy,Graphics.TOP|Graphics.HCENTER);
            g.setClip(saveX,saveY,saveW,saveH);
        }
        int w=scrW-20, y=iy+116;
        g.setColor(0x101410); g.fillRect(10,y,w,64); g.setColor(0x9A7B38);g.drawRect(10,y,w-1,63);
        Font f=Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_SMALL);g.setFont(f);
        String[] opts={mapMenuLabel(),Localization.tr("START MISSION")};
        for(int i=0;i<2;i++) {
            int row=y+9+i*24;
            if(i==playCursor){g.setColor(0x3A2C14);g.fillRect(18,row-2,w-16,20);g.setColor(0xFFE066);g.drawRect(18,row-2,w-17,19);}
            else g.setColor(0xC8C4B4);
            g.drawString(fitText(opts[i],f,w-24),scrW/2,row,Graphics.TOP|Graphics.HCENTER);
        }
    }

    private void drawDevOptions(Graphics g) {
        g.setColor(0x101410);g.fillRect(0,0,scrW,scrH);
        Font f=Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_SMALL);g.setFont(f);
        String on=Localization.tr("ON"), off=Localization.tr("OFF");
        String[] labels={Localization.tr("ANGLE: ")+(devAngle?on:off),Localization.tr("STATUS: ")+(devStatus?on:off),
            Localization.tr("TIMINGS: ")+(devTiming?on:off),Localization.tr("GEOMETRY: ")+(devGeometry?on:off),
            Localization.tr("MODEL TIME: ")+(devModel?on:off)};
        int row=Math.max(f.getHeight()+3,20), y=Math.max(4,(scrH-(labels.length+1)*row)/2);
        g.setColor(0xFFCC44);g.drawString(Localization.tr("DEVELOPER OPTIONS"),scrW/2,y,Graphics.TOP|Graphics.HCENTER);y+=row;
        for(int i=0;i<labels.length;i++){if(i==devCursor){g.setColor(0x3A2C14);g.fillRect(10,y-2,scrW-20,row);g.setColor(0xFFE066);}else g.setColor(0xC8C4B4);
            g.drawString(fitText(labels[i],f,scrW-24),scrW/2,y,Graphics.TOP|Graphics.HCENTER);y+=row;}
    }

    private static String fitText(String text, Font font, int width) {
        if (font.stringWidth(text) <= width) return text;
        String suffix = "...";
        int end = text.length();
        while (end > 0 && font.stringWidth(text.substring(0, end) + suffix) > width) end--;
        return text.substring(0, end) + suffix;
    }

    // Keep the option value visible even when a translated label is too long.
    private static String fitOption(String text, Font font, int width) {
        int split = text.indexOf(": ");
        if (split < 0 || font.stringWidth(text) <= width) return fitText(text, font, width);
        String value = text.substring(split);
        int remaining = width - font.stringWidth(value);
        if (remaining < font.stringWidth("...")) return fitText(text.substring(split + 2), font, width);
        return fitText(text.substring(0, split), font, remaining) + value;
    }

    /** Word wrap without silently cutting mission objectives on narrow screens. */
    private static int wrapEnd(String text, int start, Font font, int width) {
        if (start >= text.length()) return start;
        int end = start, lastSpace = -1;
        while (end < text.length() && font.stringWidth(text.substring(start, end + 1)) <= width) {
            if (text.charAt(end) == ' ') lastSpace = end;
            end++;
        }
        if (end < text.length() && lastSpace > start) return lastSpace;
        return end == start ? start + 1 : end;
    }
    private static int wrappedCount(String[] lines, Font font, int width) {
        int count = 0;
        for (int i = 0; i < lines.length; i++) {
            int start = 0;
            do {
                int end = wrapEnd(lines[i], start, font, width);
                count++; start = end;
                while (start < lines[i].length() && lines[i].charAt(start) == ' ') start++;
            } while (start < lines[i].length());
        }
        return count;
    }

    /** One soundtrack for each four-mission era; track zero is the menu. */
    static int musicTrackForLevel(int level) { return 1 + level / 4; }

    private void drawBriefingScreen(Graphics g) {
        g.setColor(0x101410);
        g.fillRect(0, 0, scrW, scrH);
        g.setColor(0x9A7B38);
        g.drawRect(4, 4, scrW - 9, scrH - 9);
        Font bold = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
        Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        g.setFont(bold);
        g.setColor(0xFFCC44);
        String title = GameWorld.levelDisplayName(world.currentLevel);
        if (bold.stringWidth(title) > scrW - 20) g.setFont(small);
        g.drawString(fitText(title, g.getFont(), scrW - 20), scrW >> 1, 10, Graphics.TOP | Graphics.HCENTER);

        if (!portraitsLoaded) {
            portraitsLoaded = true;
            try { generalPortrait = Image.createImage("/briefing/general.png"); } catch (Exception ignored) {}
            try { scientistPortrait = Image.createImage("/briefing/scientist.png"); } catch (Exception ignored) {}
        }
        Image portrait = world.currentLevel < 4 ? generalPortrait : scientistPortrait;
        int portraitY = 30;
        String[] lines = Localization.briefing(world.currentLevel);
        int step = small.getHeight() + 1;
        int rows = wrappedCount(lines, small, scrW - 16);
        int portraitH = scrH >= 260 ? 72 : 48;
        int availablePortrait = scrH - small.getHeight() - 8 - portraitY - 6 - rows * step;
        if (availablePortrait < portraitH) portraitH = Math.max(12, availablePortrait);
        if (portrait != null) {
            // On compact screens crop the bottom of the same pre-rendered portrait.
            g.setClip((scrW - 112) / 2, portraitY, 112, portraitH);
            g.drawImage(portrait, scrW >> 1, portraitY, Graphics.TOP | Graphics.HCENTER);
            g.setClip(0, 0, scrW, scrH);
            g.setColor(0x9A7B38);
            g.drawRect((scrW - 112) / 2 - 1, portraitY - 1, 113, portraitH + 1);
        }
        g.setFont(small);
        g.setColor(0xD0D8C8);
        int y = portraitY + portraitH + 6;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int start = 0;
            do {
                int end = wrapEnd(line, start, small, scrW - 16);
                g.drawString(line.substring(start, end), scrW >> 1, y, Graphics.TOP | Graphics.HCENTER);
                y += step; start = end;
                while (start < line.length() && line.charAt(start) == ' ') start++;
            } while (start < line.length());
        }
        g.setColor(0xFFE066);
        g.drawString(fitText(Localization.tr("PRESS FIRE / 5 TO ENTER RIFT"), small, scrW - 16), scrW >> 1, scrH - small.getHeight() - 8, Graphics.TOP | Graphics.HCENTER);
    }

    private void drawPlayingView(Graphics g) {
        // 1. Render 3D Portal World + 3D Enemies/Limbs/Weapons into PortalRenderer.screenBuffer
        long start = PortalRenderer.profiling ? System.currentTimeMillis() : 0;
        world.render3DView(PortalRenderer.screenBuffer);
        if (PortalRenderer.profiling) {
            long now = System.currentTimeMillis();
            frameRenderMs = (int)(now - start);
            start = now;
        }
        blitViewport(g);
        if (PortalRenderer.profiling) frameBlitMs = (int)(System.currentTimeMillis() - start);

        // 2. Draw crosshair at center of 3D viewport
        int cx = (viewW - PortalRenderer.VIEWPORT_WIDTH) / 2 + PortalRenderer.HALF_VIEWPORT_WIDTH;
        int cy = (viewH - PortalRenderer.VIEWPORT_HEIGHT) / 2 + PortalRenderer.HALF_VIEWPORT_HEIGHT;
        g.setColor(0x55FF55);
        g.drawLine(cx - 4, cy, cx - 2, cy);
        g.drawLine(cx + 2, cy, cx + 4, cy);
        g.drawLine(cx, cy - 4, cx, cy - 2);
        g.drawLine(cx, cy + 2, cx, cy + 4);

        // 3. Draw optional 2D BSP-Portal Automap overlay
        if (showAutomap) {
            drawAutomapOverlay(g);
        }

        // 4. Draw top HUD message banner if active - flashing when SECTOR CLEAR (kill-all complete)
        Font smallFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(smallFont);
        // 4a. Developer overlay pushes the message banner down
        int topY = world.devMode ? drawDevBar(g, smallFont) : 0;
        if (world.hudMessageTimer > 0 && world.hudMessage != null) {
            boolean isSectorClear = world.hudMessage.indexOf("SECTOR CLEAR") >= 0;
            // Flashing: skip drawing every 4 ticks (8-frame period) for flashing effect
            if (!isSectorClear || ((world.levelTick >> 2) & 1) == 0) {
                g.setColor(0x101410);
                g.fillRect(0, topY, scrW, 16);
                g.setColor(0xFFE066);
                g.drawString(fitText(Localization.tr(world.hudMessage), smallFont, scrW - 8), scrW >> 1, topY + 1, Graphics.TOP | Graphics.HCENTER);
            } else if (isSectorClear) {
                // Draw empty banner background even during flash-off to keep height
                g.setColor(0x101410);
                g.fillRect(0, topY, scrW, 16);
            }
        }

        // Show the level-local access items without reserving space when absent.
        int chipX = scrW - 12;
        if (world.hasGoldKey) { g.setColor(0xFFCC33); g.fillRect(chipX, topY + 18, 9, 7); chipX -= 12; }
        if (world.hasRedKey) { g.setColor(0xDD3333); g.fillRect(chipX, topY + 18, 9, 7); chipX -= 12; }
        if (world.hasGreenKey) { g.setColor(0x33CC55); g.fillRect(chipX, topY + 18, 9, 7); }

        // 5. Draw Chasm bottom status bar HUD
        drawStatusBar(g, smallFont);
    }

    private void drawStatusBar(Graphics g, Font font) {
        UiAssets.ensureLoaded();
        int barY = viewH;
        g.setColor(0x1C201C);
        g.fillRect(0, barY, scrW, hudH);
        g.setColor(0x786434);
        g.drawRect(0, barY, scrW - 1, hudH - 1);
        g.setFont(font);
        int fh = font.getHeight();
        // Top row: 16 px icons, but never shorter than the font (some S60 fonts are 17-18 px).
        int rowH = Math.max(16, fh);
        boolean icons = UiAssets.iconHp != null;
        int textOff = icons ? Math.max(0, (rowH - fh) >> 1) : 0;
        int iconOff = Math.max(0, (rowH - 16) >> 1);
        // Vertical offset of the second row (weapon / enemies) inside the remaining
        // space below the icon row. hudH is sized for it in ensureBuffers().
        int botOff = icons ? Math.max(0, (hudH - rowH - fh) >> 1) : 0;
        // HUD redesign (closer to original PC screenshot image-4):
        // Top row (y = barY): HP | Armor | Ammo in one row (three equal columns)
        // Bottom row (y = barY+16): Weapon name (left half) | Enemies remaining (right half)
        // No LEVEL display in HUD — level is shown in pause menu.
        if (icons) {
            int rowTop = barY;
            int rowBot = barY + rowH;
            int slotW = scrW / 3;
            // Top row: HP / Armor / Ammo centered in each third
            String hpStr = String.valueOf(world.health);
            String arStr = String.valueOf(world.armor);
            // The rifle (slot 0) has unlimited ammo, like in the original game.
            String amStr = (world.curWeapon == 0) ? Localization.tr("INF") : String.valueOf(world.ammo[world.curWeapon]);
            // Slot 0: HP
            {
                int tw = font.stringWidth(hpStr);
                int contentW = 16 + 4 + tw;
                int cx = slotW >> 1;
                int left = cx - (contentW >> 1);
                g.setColor(world.health <= 25 ? 0xFF4444 : 0xFFCC44);
                g.drawRGB(UiAssets.iconHp, 0, 16, left, rowTop + iconOff, 16, 16, true);
                g.drawString(hpStr, left + 20, rowTop + textOff, Graphics.TOP | Graphics.LEFT);
            }
            // Slot 1: Armor
            {
                int tw = font.stringWidth(arStr);
                int contentW = 16 + 4 + tw;
                int cx = slotW + (slotW >> 1);
                int left = cx - (contentW >> 1);
                g.setColor(0x88CCFF);
                g.drawRGB(UiAssets.iconAr, 0, 16, left, rowTop + iconOff, 16, 16, true);
                g.drawString(arStr, left + 20, rowTop + textOff, Graphics.TOP | Graphics.LEFT);
            }
            // Slot 2: Ammo
            {
                int tw = font.stringWidth(amStr);
                int contentW = 16 + 4 + tw;
                int cx = (slotW * 2) + (slotW >> 1);
                int left = cx - (contentW >> 1);
                g.setColor(0xD8D8C8);
                g.drawRGB(UiAssets.iconAmmo, 0, 16, left, rowTop + iconOff, 16, 16, true);
                g.drawString(amStr, left + 20, rowTop + textOff, Graphics.TOP | Graphics.LEFT);
            }
            // Bottom row: weapon name on left half, enemy count on right half
            g.setColor(0xFFE066);
            g.drawString(fitText(Localization.tr(GameWorld.WEAPON_NAMES[world.curWeapon]), font, scrW / 2 - 4), scrW >> 2, rowBot + botOff, Graphics.TOP | Graphics.HCENTER);
            g.setColor(0xFF9988);
            g.drawString(Localization.tr("ENEMIES: ") + countEnemiesAlive(), (scrW * 3) >> 2, rowBot + botOff, Graphics.TOP | Graphics.HCENTER);
            // Thin divider between top and bottom rows
            g.setColor(0x786434);
            g.drawLine(0, rowBot, scrW, rowBot);
        } else {
            // Compact (no icons): top row 3 values text, bottom row 2 values
            int rowTop = barY + 1;
            int rowBot = rowTop + fh;
            int slotW = scrW / 3;
            g.setColor(world.health <= 25 ? 0xFF4444 : 0xFFCC44);
            g.drawString(String.valueOf(world.health), slotW >> 1, rowTop, Graphics.TOP | Graphics.HCENTER);
            g.setColor(0x88CCFF);
            g.drawString(String.valueOf(world.armor), slotW + (slotW >> 1), rowTop, Graphics.TOP | Graphics.HCENTER);
            g.setColor(0xD8D8C8);
            String ammoText = (world.curWeapon == 0) ? Localization.tr("INF") : String.valueOf(world.ammo[world.curWeapon]);
            g.drawString(ammoText, (slotW * 2) + (slotW >> 1), rowTop, Graphics.TOP | Graphics.HCENTER);
            g.setColor(0xFFE066);
            g.drawString(fitText(Localization.tr(GameWorld.WEAPON_NAMES[world.curWeapon]), font, scrW / 2 - 4), scrW >> 2, rowBot, Graphics.TOP | Graphics.HCENTER);
            g.setColor(0xFF9988);
            g.drawString(Localization.tr("ENEMIES ") + countEnemiesAlive(), (scrW * 3) >> 2, rowBot, Graphics.TOP | Graphics.HCENTER);
        }
    }

    /** Monsters that are not dead and not dormant (used by the bottom HUD). */
    private int countEnemiesAlive() {
        int n = 0;
        for (int i = 0; i < world.monCount; i++) {
            int st = world.monState[i];
            if (st != GameWorld.MSTATE_INACTIVE && st != GameWorld.MSTATE_DEAD) n++;
        }
        return n;
    }

    /**
     * Compact developer overlay; optional diagnostics are enabled in its menu.
     */
    private int drawDevBar(Graphics g, Font font) {
        int fh=font.getHeight(), rows=2+(devAngle?1:0)+(devStatus?1:0)+(devTiming?1:0)+(devGeometry?2:0)+(devModel?1:0);
        int h=fh*rows+4; g.setColor(0x101410);g.fillRect(0,0,scrW,h);g.setColor(0x9A7B38);g.drawLine(0,h-1,scrW,h-1);g.setFont(font);
        int y=2;g.setColor(0x7FE0FF);g.drawString("X:"+(world.playerBody.x>>16)+" Z:"+(world.playerBody.z>>16),3,y,Graphics.TOP|Graphics.LEFT);y+=fh;
        g.setColor(0x98B890);g.drawString("FPS:"+fpsDisplay,3,y,Graphics.TOP|Graphics.LEFT);y+=fh;
        if(devAngle){int a=world.playerBody.rotation%MathUtils.FULL_CIRCLE;if(a<0)a+=MathUtils.FULL_CIRCLE;g.drawString("A:"+(int)((long)a*360/MathUtils.FULL_CIRCLE),3,y,Graphics.TOP|Graphics.LEFT);y+=fh;}
        if(devStatus){g.drawString("LIMBS:"+world.limbsSevered+" "+SHADE_TAGS[world.polyRenderer.shadingMode&3]+(appliedFastProfile?" FAST":" FULL")+(PortalRenderer.flatSurfaces?" SF":""),3,y,Graphics.TOP|Graphics.LEFT);y+=fh;}
        if(devTiming){g.drawString("L:"+avgLogic+" R:"+avgRender+" B:"+avgBlit+" P:"+avgPaintWait+" ms",3,y,Graphics.TOP|Graphics.LEFT);y+=fh;}
        if(devGeometry){g.drawString("LEAF:"+avgLeaves+" WALL:"+avgWalls+" MODEL:"+avgModels,3,y,Graphics.TOP|Graphics.LEFT);y+=fh;g.drawString("V:"+avgVertex+" G:"+avgGeometry+" E:"+avgEntities+" Q~:"+avgScan,3,y,Graphics.TOP|Graphics.LEFT);y+=fh;}
        if(devModel){g.drawString("M~:"+(avgModelWork<0?"-":String.valueOf(avgModelWork))+" ms",3,y,Graphics.TOP|Graphics.LEFT);}
        return h;
    }

    private void drawAutomapOverlay(Graphics g) {
        int mapW = Math.min(viewW - 16, 150);
        int mapH = Math.min(viewH - 24, 150);
        int mapX = (viewW - mapW) >> 1;
        int mapY = 18;

        // Semi-transparent black background: one ARGB row at a time (MIDP 2.0 drawRGB with alpha).
        int[] bgRow = new int[mapW];
        for (int i = 0; i < mapW; i++) bgRow[i] = 0x99000000;
        for (int y = 0; y < mapH; y++) {
            g.drawRGB(bgRow, 0, mapW, mapX, mapY + y, mapW, 1, true);
        }
        g.setColor(0x789868);
        g.drawRect(mapX, mapY, mapW - 1, mapH - 1);

        int cx = mapX + (mapW >> 1);
        int cy = mapY + (mapH >> 1);
        int px = world.playerBody.x >> 16;
        int pz = world.playerBody.z >> 16;

        // Everything inside the frame is clipped to its inner rectangle, so lines never leave it.
        int saveX = g.getClipX();
        int saveY = g.getClipY();
        int saveW = g.getClipWidth();
        int saveH = g.getClipHeight();
        g.setClip(mapX + 1, mapY + 1, mapW - 2, mapH - 2);

        // Walls (C3B), kept when the segment crosses the window
        int left = mapX + 1, right = mapX + mapW - 2, top = mapY + 1, bottom = mapY + mapH - 2;
        if (world.wallDefinitions != null && world.vertices != null) {
            for (int i = 0; i < world.wallDefinitions.length; i++) {
                WallDefinition w = world.wallDefinitions[i];
                if (w.disabled) continue;
                Point2D v0 = world.vertices[w.startVertexId & 0xFFFF];
                Point2D v1 = world.vertices[w.endVertexId & 0xFFFF];
                int x0 = cx + (((v0.x >> 16) - px) >> 3);
                int y0 = cy - (((v0.y >> 16) - pz) >> 3);
                int x1 = cx + (((v1.x >> 16) - px) >> 3);
                int y1 = cy - (((v1.y >> 16) - pz) >> 3);
                if ((x0 < left && x1 < left) || (x0 > right && x1 > right)
                        || (y0 < top && y1 < top) || (y0 > bottom && y1 > bottom)) {
                    continue;
                }
                g.setColor(CollisionSystem.isWallSolid(w) ? 0x88CC88 : 0x446644);
                g.drawLine(x0, y0, x1, y1);
            }
        }

        // Monsters
        for (int m = 0; m < world.monCount; m++) {
            if (world.monState[m] == GameWorld.MSTATE_INACTIVE || world.monState[m] == GameWorld.MSTATE_DORMANT) continue;
            int mx = cx + (((world.monX[m] >> 16) - px) >> 3);
            int my = cy - (((world.monZ[m] >> 16) - pz) >> 3);
            if (mx > mapX + 2 && mx < mapX + mapW - 2 && my > mapY + 2 && my < mapY + mapH - 2) {
                g.setColor(world.monState[m] == GameWorld.MSTATE_DEAD ? 0x662222 : 0xFF3333);
                g.fillRect(mx - 1, my - 1, 3, 3);
            }
        }
        g.setClip(saveX, saveY, saveW, saveH);

        // Player marker: a triangle pointing where the player faces. World forward is (sin, cos)
        // in (x, z); the map's y axis points up, so screen direction is (sin, -cos).
        int sinA = MathUtils.fastSin(world.playerBody.rotation) >> 10;
        int cosA = MathUtils.fastCos(world.playerBody.rotation) >> 10;
        int ux = sinA;
        int uy = -cosA;
        g.setColor(0xFFFF44);
        fillTriangle(g,
                cx + (ux * 6) / 64, cy + (uy * 6) / 64,
                cx + (-ux * 4 - uy * 3) / 64, cy + (-uy * 4 + ux * 3) / 64,
                cx + (-ux * 4 + uy * 3) / 64, cy + (-uy * 4 - ux * 3) / 64);
    }

    /** Filled triangle by scanlines (MIDP 2.0 Graphics has no fillTriangle). */
    private static void fillTriangle(Graphics g, int x0, int y0, int x1, int y1, int x2, int y2) {
        int minY = Math.min(y0, Math.min(y1, y2));
        int maxY = Math.max(y0, Math.max(y1, y2));
        for (int y = minY; y <= maxY; y++) {
            int xa = 0;
            int xb = 0;
            int hits = 0;
            for (int e = 0; e < 3 && hits < 2; e++) {
                int ax = e == 0 ? x0 : (e == 1 ? x1 : x2);
                int ay = e == 0 ? y0 : (e == 1 ? y1 : y2);
                int bx = e == 0 ? x1 : (e == 1 ? x2 : x0);
                int by = e == 0 ? y1 : (e == 1 ? y2 : y0);
                if (ay == by) continue;
                if (y < Math.min(ay, by) || y > Math.max(ay, by)) continue;
                int x = ax + (bx - ax) * (y - ay) / (by - ay);
                if (hits == 0) xa = x; else xb = x;
                hits++;
            }
            if (hits == 2) {
                int l = Math.min(xa, xb);
                g.fillRect(l, y, Math.abs(xb - xa) + 1, 1);
            }
        }
    }

    private void drawPauseOverlay(Graphics g) {
        int boxW = scrW - 32;
        int boxH = 32 + (PAUSE_ITEMS + (world.devMode ? 1 : 0)) * 19 + 8;
        int boxX = 16;
        int boxY = (viewH - boxH) >> 1;

        g.setColor(0x101410);
        g.fillRect(boxX, boxY, boxW, boxH);
        g.setColor(0x9A7B38);
        g.drawRect(boxX, boxY, boxW - 1, boxH - 1);

        Font bold = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        g.setFont(bold);
        g.setColor(0xFFCC44);
        g.drawString(Localization.tr("GAME PAUSED"), scrW >> 1, boxY + 8, Graphics.TOP | Graphics.HCENTER);

        String[] opts = {
            Localization.tr(TextTable.get("PAUSE_RESUME", "RESUME MISSION")),
            Localization.tr(TextTable.get("PAUSE_OPTIONS", "OPTIONS")),
            Localization.tr(TextTable.get("PAUSE_DEVMODE_PREFIX", "DEV MODE: ")) + (world.devMode ? Localization.tr(TextTable.get("ON_OFF_ON", "ON")) : Localization.tr(TextTable.get("ON_OFF_OFF", "OFF"))),
            Localization.tr("DEVELOPER OPTIONS"),
            Localization.tr(TextTable.get("PAUSE_SKIP", "SKIP TO NEXT LEVEL")),
            Localization.tr(TextTable.get("PAUSE_MAINMENU", "MAIN MENU")),
            Localization.tr(TextTable.get("PAUSE_QUIT", "QUIT TO PHONE"))
        };

        int y = boxY + 32;
        for (int i = 0; i < opts.length; i++) {
            if (i == 3 && !world.devMode) continue;
            if ((world.devMode ? i : (i > 3 ? i-1 : i)) == pauseCursor) {
                g.setColor(0x3A2C14);
                g.fillRect(boxX + 8, y - 2, boxW - 16, 18);
                g.setColor(0xFFE066);
            } else {
                g.setColor(0xC8C4B4);
            }
            g.drawString(fitText(opts[i], bold, boxW - 20), scrW >> 1, y, Graphics.TOP | Graphics.HCENTER);
            y += 19;
        }
    }

    private void drawOptionsScreen(Graphics g) {
        // Options screen used from both Main Menu and Pause
        // Determine context: if coming from pause, draw on top of paused view, else full background
        if (optionsReturnScreen == SCREEN_MAIN_MENU) {
            UiAssets.ensureLoaded();
            if (UiAssets.tile != null && UiAssets.tileW > 0) {
                for (int yy = 0; yy < scrH; yy += UiAssets.tileH) {
                    for (int xx = 0; xx < scrW; xx += UiAssets.tileW) {
                        g.drawRGB(UiAssets.tile, 0, UiAssets.tileW, xx, yy, UiAssets.tileW, UiAssets.tileH, true);
                    }
                }
            } else {
                g.setColor(0x121412);
                g.fillRect(0, 0, scrW, scrH);
            }
        } else {
            // Pause context: dim the playing view is already underneath, draw semi box
            // Just draw a dark overlay first
            g.setColor(0x101410);
            g.fillRect(0, 0, scrW, scrH);
        }

        String shadeStr = Localization.tr(PolyRenderer3D.SHADE_NAMES[world.polyRenderer.shadingMode]);
        String behaviorStr = Localization.tr(GameWorld.ENEMY_BEHAVIOR_NAMES[world.enemyBehavior]);
        // Шейдинг имена тоже могут быть в открытом тексте
        String onStr = Localization.tr(TextTable.get("ON_OFF_ON", "ON"));
        String offStr = Localization.tr(TextTable.get("ON_OFF_OFF", "OFF"));
        String[] opts = {
            Localization.tr(TextTable.get("OPTIONS_SHADING_PREFIX", "3D SHADING: ")) + shadeStr,
            Localization.tr(TextTable.get("OPTIONS_MUSIC_PREFIX", "MUSIC: ")) + (sound != null && sound.musicEnabled ? onStr : offStr),
            Localization.tr(TextTable.get("OPTIONS_SFX_PREFIX", "SOUND FX: ")) + (sound != null && sound.sfxEnabled ? onStr : offStr),
            Localization.tr("DIFFICULTY: ") + behaviorStr,
            Localization.tr("FAST PROFILE: ") + (fastProfile ? onStr : offStr),
            Localization.tr("FLAT FLOORS: ") + (PortalRenderer.flatSurfaces ? onStr : offStr),
            Localization.tr("PERSPECTIVE: ") + (world.polyRenderer.perspectiveCorrect ? onStr : offStr),
            Localization.tr("LANGUAGE: ") + (Localization.getLanguage() == Localization.UKRAINIAN ? "УКРАЇНСЬКА" : "ENGLISH")
        };

        int boxW = scrW - 20;
        Font smallFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        int rowHeight = Math.max(smallFont.getHeight() + 2, Math.min(22, (scrH - 52) / OPTIONS_ITEMS));
        int visibleRows = Math.max(1, Math.min(OPTIONS_ITEMS, (scrH - 48) / rowHeight));
        int firstRow = Math.max(0, Math.min(optionsCursor - visibleRows + 1, OPTIONS_ITEMS - visibleRows));
        int boxH = 32 + visibleRows * rowHeight + 8;
        int boxX = 10;
        int boxY = (scrH - boxH) >> 1;
        // Keep box on screen
        if (boxY < 4) boxY = 4;
        g.setColor(0x101410);
        g.fillRect(boxX, boxY, boxW, boxH);
        g.setColor(0x9A7B38);
        g.drawRect(boxX, boxY, boxW - 1, boxH - 1);
        g.setColor(0x52401C);
        g.drawRect(boxX + 2, boxY + 2, boxW - 5, boxH - 5);

        g.setFont(smallFont);
        g.setColor(0xFFCC44);
        g.drawString(Localization.tr("OPTIONS"), scrW >> 1, boxY + 6, Graphics.TOP | Graphics.HCENTER);

        int y = boxY + 32;
        for (int i = firstRow; i < firstRow + visibleRows; i++) {
            int iy = y + (i - firstRow) * rowHeight;
            if (i == optionsCursor) {
                g.setColor(0x3A2C14);
                g.fillRect(boxX + 8, iy - 2, boxW - 16, rowHeight - 2);
                g.setColor(0xFFE066);
                g.drawRect(boxX + 8, iy - 2, boxW - 17, rowHeight - 3);
                g.drawString(fitOption(opts[i], smallFont, boxW - 22), scrW >> 1, iy, Graphics.TOP | Graphics.HCENTER);
            } else {
                g.setColor(0xC8C4B4);
                g.drawString(fitOption(opts[i], smallFont, boxW - 22), scrW >> 1, iy, Graphics.TOP | Graphics.HCENTER);
            }
        }
    }

    private void drawControlsScreen(Graphics g) {
        g.setColor(0x101410);
        g.fillRect(0, 0, scrW, scrH);
        g.setColor(0x9A7B38);
        g.drawRect(4, 4, scrW - 9, scrH - 9);

        Font bold = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
        Font plain = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        g.setFont(bold);
        g.setColor(0xFFCC44);
        g.drawString(Localization.tr("CONTROLS & HELP"), scrW >> 1, 12, Graphics.TOP | Graphics.HCENTER);

        String[] keys = {
            "2 / 8", "4 / 6", "1 / 3", "5", "7", "9", "*", "#", "0", "SOFT"
        };
        String[] acts = {
            "Forward / back",
            "Turn left / right",
            "Strafe left / right",
            "Fire & dismember",
            "Prev weapon",
            "Next weapon",
            "Next level (when clear)",
            "Level map (toggle)",
            "Jump",
            "Pause menu"
        };
        g.setFont(plain);
        int y = 36;
        int rowStep = Math.max(plain.getHeight() + 1, Math.min(18, (scrH - 70) / keys.length));
        for (int i = 0; i < keys.length; i++) {
            g.setColor(0xFFE066);
            g.drawString(keys[i], 14, y, Graphics.TOP | Graphics.LEFT);
            g.setColor(0xD0D8C8);
            g.drawString(fitText(Localization.tr(acts[i]), plain, scrW - 84), 78, y, Graphics.TOP | Graphics.LEFT);
            y += rowStep;
        }

        // Tips are optional; never overlap the controls or return prompt on
        // short landscape screens.
        g.setColor(0x9A9A88);
        String[] tips = { "TIP: aim at the enemy and fire;", "sever arms & head for bonus kills.",
            "Clear every enemy, then press *.", "Pause > DEV MODE: god mode, position,", "FPS and coordinates shown at the top." };
        int tipY = y + 6, footerY = scrH - 24;
        for (int i = 0; i < tips.length && tipY + plain.getHeight() < footerY; i++, tipY += plain.getHeight() + 3)
            g.drawString(fitText(Localization.tr(tips[i]), plain, scrW - 28), 14, tipY, Graphics.TOP | Graphics.LEFT);

        g.setFont(bold);
        g.setColor(0xFFE066);
        g.drawString(fitText(Localization.tr("PRESS ANY KEY TO RETURN"), g.getFont(), scrW - 28), scrW >> 1, scrH - 24, Graphics.TOP | Graphics.HCENTER);
    }

    private void drawVictoryScreen(Graphics g) {
        g.setColor(0x101410);
        g.fillRect(0, 0, scrW, scrH);
        g.setColor(0x9A7B38);
        g.drawRect(4, 4, scrW - 9, scrH - 9);

        Font bold = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
        Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);

        g.setFont(bold);
        g.setColor(0xFFCC44);
        g.drawString(Localization.tr("MISSIONS COMPLETE"), scrW >> 1, 24, Graphics.TOP | Graphics.HCENTER);

        g.setFont(small);
        g.setColor(0xD0D8C8);
        int y = 58;
        String[] ending = { "THE TIME JUDGE HAS FALLEN.", "THE RIFTS ARE CLOSING.",
                "THE INVASION IS OVER.", "HUMANITY HAS A FUTURE AGAIN." };
        int step = Math.max(small.getHeight(), 18);
        for (int i = 0; i < ending.length; i++) {
            g.drawString(fitText(Localization.tr(ending[i]), small, scrW - 16), scrW >> 1, y, Graphics.TOP | Graphics.HCENTER);
            y += step;
        }
        y += 6;
        g.drawString(fitText(Localization.tr("MONSTERS DEFEATED: ") + world.monstersKilled, small, scrW - 16), scrW >> 1, y, Graphics.TOP | Graphics.HCENTER);
        g.setColor(0xFFE066);
        g.drawString(fitText(Localization.tr("PRESS FIRE FOR MAIN MENU"), small, scrW - 16), scrW >> 1, scrH - small.getHeight() - 8, Graphics.TOP | Graphics.HCENTER);
    }

    // ==================== Keypad Input Handling ====================

    protected void keyPressed(int keyCode) {
        int action = 0;
        try {
            action = getGameAction(keyCode);
        } catch (Exception e) {}

        boolean isSoftKey = (keyCode == KEY_SOFT_LEFT1 || keyCode == KEY_SOFT_RIGHT1
                || keyCode == KEY_SOFT_LEFT2 || keyCode == KEY_SOFT_RIGHT2
                || keyCode == KEY_SE_BACK);
        // Explicit keypad and soft-key meanings take precedence over device mappings.
        if ((keyCode >= KEY_NUM0 && keyCode <= KEY_NUM9) || keyCode == KEY_STAR || keyCode == KEY_POUND || isSoftKey) action = 0;

        if (screenState == SCREEN_SOUND_PROMPT) {
            if (keyCode == KEY_SOFT_LEFT1 || keyCode == KEY_SOFT_LEFT2) finishSoundPrompt(true);
            else if (keyCode == KEY_SOFT_RIGHT1 || keyCode == KEY_SOFT_RIGHT2 || keyCode == KEY_SE_BACK) finishSoundPrompt(false);
            else if (keyCode == KEY_NUM4 || action == LEFT || keyCode == KEY_NUM2 || action == UP) soundPromptYes = true;
            else if (keyCode == KEY_NUM6 || action == RIGHT || keyCode == KEY_NUM8 || action == DOWN) soundPromptYes = false;
            else if (keyCode == KEY_NUM5 || action == FIRE) finishSoundPrompt(soundPromptYes);
            return;
        }

        if (screenState == SCREEN_MAIN_MENU) {
            if (keyCode == KEY_NUM2 || action == UP) {
                menuCursor = (menuCursor + 3) % 4;
            } else if (keyCode == KEY_NUM8 || action == DOWN) {
                menuCursor = (menuCursor + 1) % 4;
            } else if (keyCode == KEY_NUM5 || action == FIRE || keyCode == KEY_SOFT_LEFT1) {
                handleMainMenuSelect();
            } else if (keyCode == KEY_SOFT_RIGHT1 || keyCode == KEY_SE_BACK) {
                // Back does nothing on main menu
            }
            return;
        }

        if (screenState == SCREEN_PLAY_MENU) {
            if(keyCode==KEY_NUM2 || action==UP || keyCode==KEY_NUM8 || action==DOWN) playCursor=1-playCursor;
            else if(playCursor==0 && (keyCode==KEY_NUM4 || action==LEFT || keyCode==KEY_NUM6 || action==RIGHT)) {
                int direction=(keyCode==KEY_NUM4 || action==LEFT)?-1:1;
                selectedStartLevel=(selectedStartLevel+direction+GameWorld.NUM_LEVELS)%GameWorld.NUM_LEVELS;
                if(midlet!=null)midlet.saveSettings();
            } else if(keyCode==KEY_NUM5 || action==FIRE || keyCode==KEY_SOFT_LEFT1) {
                if(playCursor==1){world.resetInventory();world.loadLevel(selectedStartLevel);screenState=SCREEN_BRIEFING;if(sound!=null)sound.playMusic(musicTrackForLevel(selectedStartLevel));}
            } else if(keyCode==KEY_NUM9 || keyCode==KEY_SOFT_RIGHT1 || keyCode==KEY_SE_BACK) screenState=SCREEN_MAIN_MENU;
            return;
        }
        if (screenState == SCREEN_DEV_OPTIONS) {
            if(keyCode==KEY_NUM2 || action==UP)devCursor=(devCursor+4)%5;
            else if(keyCode==KEY_NUM8 || action==DOWN)devCursor=(devCursor+1)%5;
            else if(keyCode==KEY_NUM5 || action==FIRE || keyCode==KEY_NUM4 || action==LEFT || keyCode==KEY_NUM6 || action==RIGHT || keyCode==KEY_SOFT_LEFT1){
                switch(devCursor){case 0:devAngle=!devAngle;break;case 1:devStatus=!devStatus;break;case 2:devTiming=!devTiming;break;case 3:devGeometry=!devGeometry;break;case 4:devModel=!devModel;break;}
            } else if(keyCode==KEY_NUM9 || keyCode==KEY_SOFT_RIGHT1 || keyCode==KEY_SE_BACK)screenState=SCREEN_PAUSED;
            return;
        }

        if (screenState == SCREEN_OPTIONS) {
            if (keyCode == KEY_NUM2 || action == UP) {
                optionsCursor = (optionsCursor + OPTIONS_ITEMS - 1) % OPTIONS_ITEMS;
            } else if (keyCode == KEY_NUM8 || action == DOWN) {
                optionsCursor = (optionsCursor + 1) % OPTIONS_ITEMS;
            } else if (keyCode == KEY_NUM5 || action == FIRE || keyCode == KEY_SOFT_LEFT1
                    || keyCode == KEY_NUM4 || action == LEFT || keyCode == KEY_NUM6 || action == RIGHT) {
                handleOptionsSelect();
            } else if (keyCode == KEY_SOFT_RIGHT1 || keyCode == KEY_SE_BACK || keyCode == KEY_NUM9) {
                // Return to caller screen, save settings
                if (midlet != null) midlet.saveSettings();
                screenState = optionsReturnScreen;
            }
            return;
        }

        if (screenState == SCREEN_BRIEFING) {
            if (keyCode == KEY_NUM5 || action == FIRE || isSoftKey) {
                screenState = SCREEN_PLAYING;
            }
            return;
        }

        if (screenState == SCREEN_CONTROLS) {
            screenState = SCREEN_MAIN_MENU;
            return;
        }

        if (screenState == SCREEN_VICTORY) {
            if (keyCode == KEY_NUM5 || action == FIRE || isSoftKey) {
                screenState = SCREEN_MAIN_MENU;
            }
            return;
        }

        if (screenState == SCREEN_PAUSED) {
            if (keyCode == KEY_NUM2 || action == UP) {
                pauseCursor = (pauseCursor + PAUSE_ITEMS + (world.devMode ? 1 : 0) - 1) % (PAUSE_ITEMS + (world.devMode ? 1 : 0));
            } else if (keyCode == KEY_NUM8 || action == DOWN) {
                pauseCursor = (pauseCursor + 1) % (PAUSE_ITEMS + (world.devMode ? 1 : 0));
            } else if (keyCode == KEY_NUM5 || action == FIRE || keyCode == KEY_SOFT_LEFT1) {
                handlePauseSelect();
            } else if (keyCode == KEY_NUM9 || keyCode == KEY_SOFT_RIGHT1 || keyCode == KEY_SE_BACK) {
                screenState = SCREEN_PLAYING;
            }
            return;
        }

        // SCREEN_PLAYING
        if (isSoftKey) {
            clearHeldKeys();
            pauseCursor = 0;
            screenState = SCREEN_PAUSED;
            return;
        }

        switch (keyCode) {
            case KEY_NUM2: kUp = true; break;
            case KEY_NUM8: kDown = true; break;
            case KEY_NUM4: kLeft = true; break;
            case KEY_NUM6: kRight = true; break;
            case KEY_NUM1: kStrafeL = true; break;
            case KEY_NUM3: kStrafeR = true; break;
            case KEY_NUM5: kFire = true; break;
            case KEY_NUM7: world.switchWeapon(-1); break;
            case KEY_NUM9: world.switchWeapon(1); break;
            case KEY_NUM0: world.triggerJump(); break;
            case KEY_STAR: world.interactOrNextLevel(); break;
            case KEY_POUND: showAutomap = !showAutomap; break;
            default:
                if (action == UP) kUp = true;
                else if (action == DOWN) kDown = true;
                else if (action == LEFT) kLeft = true;
                else if (action == RIGHT) kRight = true;
                else if (action == FIRE) kFire = true;
                break;
        }
    }

    protected void keyReleased(int keyCode) {
        int action = 0;
        try {
            action = getGameAction(keyCode);
        } catch (Exception e) {}

        switch (keyCode) {
            case KEY_NUM2: kUp = false; break;
            case KEY_NUM8: kDown = false; break;
            case KEY_NUM4: kLeft = false; break;
            case KEY_NUM6: kRight = false; break;
            case KEY_NUM1: kStrafeL = false; break;
            case KEY_NUM3: kStrafeR = false; break;
            case KEY_NUM5: kFire = false; break;
            default:
                if (action == UP) kUp = false;
                else if (action == DOWN) kDown = false;
                else if (action == LEFT) kLeft = false;
                else if (action == RIGHT) kRight = false;
                else if (action == FIRE) kFire = false;
                break;
        }
    }

    protected void hideNotify() { clearHeldKeys(); }

    private void clearHeldKeys() {
        kUp = kDown = kLeft = kRight = kStrafeL = kStrafeR = kFire = false;
    }

    private void handleMainMenuSelect() {
        switch(menuCursor){
            case 0: playCursor=0;screenState=SCREEN_PLAY_MENU;break;
            case 1: optionsReturnScreen=SCREEN_MAIN_MENU;optionsCursor=0;screenState=SCREEN_OPTIONS;break;
            case 2: screenState=SCREEN_CONTROLS;break;
            case 3: if(midlet!=null)midlet.exitGame();break;
        }
    }

    private void handleOptionsSelect() {
        switch (optionsCursor) {
            case 0:
                world.polyRenderer.cycleShadingMode();
                if (midlet != null) midlet.saveSettings();
                break;
            case 1:
                if (sound != null) {
                    sound.setMusicEnabled(!sound.musicEnabled);
                    if (midlet != null) midlet.saveSettings();
                }
                break;
            case 2:
                if (sound != null) {
                    sound.sfxEnabled = !sound.sfxEnabled;
                    if (midlet != null) midlet.saveSettings();
                }
                break;
            case 3:
                world.setDifficulty(world.enemyBehavior == GameWorld.ENEMY_SIMPLE ? GameWorld.ENEMY_MEDIUM
                        : world.enemyBehavior == GameWorld.ENEMY_MEDIUM ? GameWorld.ENEMY_AGGRESSIVE : GameWorld.ENEMY_SIMPLE);
                if (midlet != null) midlet.saveSettings();
                break;
            case 4:
                setFastProfile(!fastProfile);
                if (midlet != null) midlet.saveSettings();
                break;
            case 5:
                setFlatSurfaces(!PortalRenderer.flatSurfaces);
                if (midlet != null) midlet.saveSettings();
                break;
            case 6:
                world.polyRenderer.perspectiveCorrect = !world.polyRenderer.perspectiveCorrect;
                if (midlet != null) midlet.saveSettings();
                break;
            case 7:
                Localization.setLanguage(Localization.getLanguage() == Localization.ENGLISH ? Localization.UKRAINIAN : Localization.ENGLISH);
                if (midlet != null) midlet.saveSettings();
                break;
        }
    }

    private void handlePauseSelect() {
        int selection = !world.devMode && pauseCursor >= 3 ? pauseCursor+1 : pauseCursor;
        switch (selection) {
            case 0:
                screenState = SCREEN_PLAYING;
                break;
            case 1:
                optionsReturnScreen = SCREEN_PAUSED;
                optionsCursor = 0;
                screenState = SCREEN_OPTIONS;
                break;
            case 2:
                // Developer mode: god mode + debug overlay. Stay in the menu so the state is visible.
                world.devMode = !world.devMode;
                break;
            case 3:
                devCursor=0;screenState=SCREEN_DEV_OPTIONS;
                break;
            case 4:
                world.levelCompleted = true;
                screenState = SCREEN_PLAYING;
                break;
            case 5:
                screenState = SCREEN_MAIN_MENU;
                if (sound != null) sound.playMusic(0);
                break;
            case 6:
                if (midlet != null) midlet.exitGame();
                break;
        }
    }
}
