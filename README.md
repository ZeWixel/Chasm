# Chasm: The Rift — J2ME Edition (Nokia S60 & Sony Ericsson)

A Java ME (`CLDC 1.1` / `MIDP 2.0`) port of the 1997 DOS 3D first-person shooter **Chasm: The Rift** (Action Forms), engineered specifically for **Nokia S60** and **Sony Ericsson** keypad feature phones.

## Key Engine Architecture

1. **C3D2/C3B BSP-Portal World Renderer (`PortalRenderer`)**:
   - Adapted from `CovertOps3D-RE`'s BSP-portal engine (`PortalRenderer`, `CustomLevelLoader`, `CustomMaterialSet`, `BSPNode`, `Sector`, `WallDefinition`, `RenderUtils`).
   - All sixteen missions are independently authored grids in `tools/campaign/levels.json`, compiled into C3B (`res/levels/level1.c3b` … `level16.c3b`). They contain 245, 227, 242, 118, 164, 132, 164, 140, 170, 169, 152, 149, 220, 220, 236 and 220 traversable cells respectively; every map stays within the 256-cell limit and requires a jump on the route to the objective.
   - MAP.01 recreates the screenshot's broad generator court, fenced transformer island, branching service corridors, separate control/turbine rooms and a raised exit catwalk. M03 is a coarse 242-cell adaptation of its supplied J2ME minimap, with approximate service corridors, reactor rooms, three keyed chokepoints, varied lab/wiring wall materials, room-specific floors and ceilings, equipment props and localized lights; it is intentionally not claimed as an exact original-map reconstruction. Room, corridor, floor and ceiling regions use different original material slots, including illuminated wall panels; authored light sources and machinery props reinforce each zone. The other industrial missions use the `RESOURCE.01` / `FLOORS.01` palette; the Egyptian missions use stone textures from `tex.zip`, the medieval city uses masonry, timber and bookcase textures, and the fourth episode uses technological wall textures from the same archive. Horizontal surfaces use separately selected floor/ceiling textures, including stone, sand, cobbles and wood.


2. **Software 3D Polygon Renderer Without a Z-Buffer (`PolyRenderer3D`)**:
   - Zero Z-buffer allocation or per-pixel depth buffer reads/writes.
   - Integrates directly into `PortalRenderer`'s back-to-front visible sector loop, sorting 3D entities per sector by view depth and sorting front-facing triangles per model back-to-front (Painter's Algorithm).
   - Clips every rasterized 3D polygon scanline against the active sector's exact portal column occlusion window (`[Sector.floorClip[x], Sector.ceilingClip[x]]`).
   - Supports four shading modes: Vertex Colors / Vertex Painting, Flat Shading, Flat + Vertex Colors, and affine Texture Mapping from the original model atlases (see *Polygonal 3D render modes* below).

3. **Authentic `.CAR` Multi-Part Dismemberment System (`Model3D` & `GameWorld`)**:
   - Preserves all 8 original `.CAR` body-part polygon bitmask groups (`1=LeftHand`, `2=LeftHandSeparated`, `4=RightHand`, `8=RightHandSeparated`, `16=Head`, `32=HeadSeparated`, `64=Body`, `128=WeaponFire`) and all 3 embedded detached body-part submodels (`submodels[0..2]`: severed Right Arm + Weapon, severed Left Arm, and severed Head).
   - Damaging enemies progressively severs their Right Arm + Weapon (disabling ranged attacks and exposing the bloody right shoulder stump), Left Arm (disabling all attacks and exposing the left shoulder stump), and Head (decapitation), while spawning the corresponding 3D detached limb submodels that fly through the air and come to rest on the sector floor.

4. **General MIDI Music & Chasm WAV Sound Effects (`SoundManager`)**:
   - General MIDI tracks (`/res/mus_menu.mid`, `/res/mus_lvl1..4.mid`) and 8 kHz mono PCM WAV sound effects (`/res/sfx_*.wav`, 14 files) built from the original Chasm sound archive.

## Branch status (2026-11-11)

Sixteen custom missions ship in order: **The Power Station**, **The Military Base**,
**The Underground Base**, **The Pit of Sarcophagus**, **Dead River**, **Underdune**,
**The Tomb of Death**, **The Curse of The Pharaohs**, **The City of Dander**,
**The Fortress of Desolation**, **Subterranean Horror**, **Phantom's Keep**,
**The Weird Dimension**, **Forsaken in Time**, **Abreast With Terror** and
**Beyond Reality**. Each has rooms, corridors and
raised platforms; the first, second, fifth, ninth, tenth, twelfth and thirteenth have
outdoor areas. The fifth starts the Egyptian era; missions 5–12 use gold keys and
missions 13–16 return to access cards. Locked doors open by
approaching with the matching key, and keys reset on level load. Indoor ceilings and the outdoor sky boundary both sit at 128 units, without a
24-unit artificial ceiling rim. Doorways retain their supporting jambs, and outdoor
start and exit markers remain open to sky. The two M09 houses, the temple and three M10 buildings have tiled roofs with 45-degree slopes from the walls, separately joined diagonal corners, flat centres and projecting wooden eaves. The 64-unit rise is half the wall height; these are visual approximations, not original level geometry.

To complete a level, defeat every enemy and press `*`; there is no exit marker.
Masked fences have transparent holes and block movement, but not sight or shots.
In mission 4, press `*` near the switch to start the animated fan, then lure the
weapon-immune Sarcophagus towards it; the wheel also kills a player at its center.
This is an original simplified encounter inspired by the fan puzzle, **not** a full
recreation: the multiple original switches, fan suction on the player, toxic drain,
moving bridge and other original scripted mechanisms are not implemented.

Mission 7 includes a damaging lava pool with a safe raised bridge; touching lava
deals damage periodically, while jumping above it is safe. Mission 8 has a two-stage
statue encounter: shooting the statue releases its guardian; then either shooting
the guardian or destroying the statue defeats it. The guardian has 600 HP; destroying
the statue remains an alternative shortcut. The guardian can no longer act as
an invulnerable shield in front of the statue, and a hint appears when it is the last
hidden enemy. This is a **simplified interpretation**, not the original Sphinx encounter:
the available demo assets do not contain the Sphinx model, so the guardian uses the
Sarcophagus model as requested, and the original timed collapse/escape is not implemented.
The freestanding boss statue is an independently built two-sided approximation made from
two back-to-back copies of the original Pharaoh front. Ordinary Pharaoh statues remain
single-sided and are placed against solid walls, facing the room. On death, the
Sarcophagus-model encounters eject textured arm and head fragments. Since the original
asset has no detached parts, these are approximations cut from its main mesh;
they are not original gore models. The fan boss remains weapon-immune.
As on other levels, press `*` after every enemy is defeated.

Mission 9 begins the medieval episode: explore a street, an inn, a library and a
temple holding the gold key; jump onto the raised area inside the temple, then walk
through the level-floor covered passage to the city gate. Mission 5 uses the same
flat covered entrance and a raised key area. It is
an original, compact interpretation, not a replica of Dander. Its enemy roster uses
available models; the original Werehog is not yet included. The exit rule still
only requires killing every enemy and pressing `*`, so the route test does not prove
that every combat strategy must visit the gate or make the jump.

Missions 10 and 11 continue the medieval episode with a fortress courtyard and keep,
then winding underground chambers and a locked vault. These are independently
authored approximations, not replicas of the original maps. As with earlier missions,
completion requires defeating all enemies and pressing `*`, rather than reaching a
specific exit; automated route checks do not constitute a combat playthrough.

Mission 12, Phantom's Keep, has a gold-key route to an outdoor arena. Press `*`
near each of the three switches; after all are active, lure the weapon-immune boss
onto the glowing circle. The fight is an independently authored approximation of
the original three-switch light puzzle, not a recreation: the available data lacks
the Phantom model, so the boss uses the Sarcophagus model and ordinary enemy attacks.
When an original boss model is unavailable, Sarcophagus is the chosen fallback.
The switch order is unrestricted and the effect is a floor marker, not the original
light beam.

Missions 13–16 use technological corridors, a rift yard, raised key chambers and
green/red access doors. They are independently authored interpretations, not the
original layouts; unavailable episode-four enemies use the existing roster.

Mission 16 has a simplified Time Judge encounter: shoot the boss until stunned,
then shoot the exposed heart across the arena. After 320 game ticks the boss
recovers and can be stunned again; damage already done to the heart is retained.
The original boss model is unavailable, so Sarcophagus is used as a stand-in. The
heart is a separately authored animated silhouette with an original heart texture;
it is outside the boss. Entering the real Time Judge and its original mechanics
are not reproduced. Defeat all enemies and press `*` for the victory screen.

All sixteen mission slots are playable as custom approximations, not a complete
recreation of the original campaign: enemies, weapons, original geometry and story
mechanisms remain missing. Automated route tests remove enemies; the scripted final
boss test also walks from spawn with other enemies removed and god mode enabled.
A complete human playthrough and feature-phone testing have not been performed.

Briefings use cropped screenshots of the original general and Strickland cutscenes
(source: `res/briefing/SOURCES.txt`); the ending is a short original text for this
adaptation, not the original ending cutscene. Four generated MIDI themes play by
era (missions 1–4, 5–8, 9–12, 13–16). Weapon flashes and blood impacts are new
pixel-art sprites; blood uses the sector portal clipping window.

## Editable resources in the JAR

The main menu's **PLAY** entry opens mission selection. Left/right selects a
mission and the static preview switches by episode; select **START MISSION**
to begin. The four previews are pre-rendered from this port's own levels using `tools/EpisodePreviewBake.java`.

Weapon frames, muzzle flashes, blood, HUD and model atlases are directly loaded
from editable PNG files. The JAR also contains editable mesh/animation JSON and
campaign source JSON; first-person weapon meshes and their atlases are excluded
from the shipped JAR (IDs 11–16 are empty placeholders). The source repository
retains those inputs solely for offline sprite regeneration. Binary models and
levels are still compiled runtime data and
must be rebuilt after geometry edits. Existing wall/floor textures are 4-bit BMP,
and audio is WAV/MIDI. See `open/README.txt` inside the JAR for paths, limits,
repacking instructions and the mesh JSON converter. Model PNG edits show in
**TEXTURE** shading mode; colours above the 254-entry palette are quantized.
Non-weapon model atlases originally taller than 256 pixels are halved in
both dimensions (odd heights round up); weapon atlases retain their original
64-pixel width and full height, as do smaller atlases. Their UVs retain source precision and are scaled at texel
sampling time, including detached limbs; the PNG and binary fallback use the same dimensions.
Replacing images and reinstalling the JAR is supported, but phone memory and
performance of this larger resource package have not been tested on a device.

## Release Artifacts

- `/releases/ChasmTheRift.jar` — Preverified J2ME MIDlet suite (`CLDC-1.1` / `MIDP-2.0`)
- `/releases/ChasmTheRift.jad` — JAD descriptor

## Building from Source

```bash
./build.sh
```

`build.sh` does everything: it downloads a JDK 8 and the `LLM-J2ME-SUITE` stubs into
`/tmp` on the first run, compiles `src/` with `-source 1.3 -target 1.1`, runs ProGuard
(shrinking/obfuscation, the MIDlet entry point is kept) and writes:

- `releases/ChasmTheRift.jar` — the suite (device-specific size limits vary)
- `releases/ChasmTheRift.jad` — descriptor with the JAR size and the MIDlet class

Requirements: Linux/macOS shell with `bash`, `curl`, `unzip`, `python3` and network access
on the first build. There is no `javac` requirement on `PATH`; the script uses its own JDK.
Assets are already committed under `res/`, so `./build.sh` alone is enough for a normal
build.

## Installing and running

1. Copy **both** `ChasmTheRift.jar` and `ChasmTheRift.jad` into the same folder on the
   phone (memory card or `Applications`), then install the JAD. The JAR alone also works
   on Nokia S60: *Menu → Applications → Install*, point it at the JAR.
2. On Android/desktop use a MIDP 2.0 emulator, e.g. **J2ME Loader** (Android) or
   **KEmulator** (Windows). Load the JAR and give the emulator a keypad (the game uses
   `1`–`9`, `*`, `0`, `#` and the left soft key).
3. Device requirements: CLDC 1.1, MIDP 2.0, a colour screen. The canvas renders the
   3D view to the available screen area at native resolution and lays out the HUD
   using the device font. FAST uses a smaller centered view without scaling. Sound uses MIDP audio and is optional: if
   `jsr135` or the sound files are missing the game still runs.
4. At each app launch, a sound question appears before the main menu. Choose YES or NO
   with `4` / `6` and confirm with `5` (or use the left/right soft key). The answer
   enables or disables both music and sound effects; these can be changed separately in
   Options. The highlighted answer starts from the saved sound settings. *NEW GAME* starts at the
   selected level (level 1 = Power Station by default). Select the map row and press
   `4` / `6` (left / right) to choose a mission. *CONTROLS & HELP* shows the key
   table. *OPTIONS* contains language (English by default, or Ukrainian), difficulty,
   model texturing, sound and performance settings. Settings and the start level are
   saved in the MIDlet's record store; level progress itself is not saved. Older records
   default to English and affine mapping. Ukrainian needs a device font with Cyrillic glyphs.

### Difficulty

**Easy** preserves this port's previous simple AI, health and damage. **Medium**
uses Hard's detection range but Easy's health, damage and attack ranges. **Hard**
(previously Classic) uses the previous aggressive AI and original LIFE / Kick / projectile power values
for the represented enemies. The data source is `[MONSTERS]` and `[ROCKETS]` in the
original shareware `CSM.BIN` / `CHASM.INF`; Lionman and Viking use retail 230 HP /
45 melee rather than the archive's 180 / 35, and later bosses use retail values from
[the original stats guide](https://steamcommunity.com/sharedfiles/filedetails/?id=2874948154).
The Judge's heart has 300 HP in Hard. On an in-progress difficulty change, living
health (including the heart) is rescaled proportionally. The port still has simplified
AI, attack timings, ranges, instant-hit projectiles and boss mechanics; this is not a
complete recreation of original combat. For example, Stratos' two 5-damage projectiles
are represented as one 10-damage hit. The Hard Judge uses 6000 HP in this
adaptation rather than the original worm/heart phases. Values for unavailable boss
attacks come from the guide, and the exact Mong hitscan damage differs between sources;
the bundled archive specifies 16. Existing Classic saves load as Hard. Real-device
balancing has not been tested. Each mission now starts at least 576 world units
from enemies; the nine existing barrels are placed near regular enemies. In an
automated stationary test there is no opening damage during the first 60 ticks,
but enemies can still approach and attack after that.

## Tests

```bash
./tests/run_tests.sh
```

Builds the suite and runs the headless regression tests in `tests/chasm` against
`releases/ChasmTheRift.jar` (J2ME stubs on the classpath, no device needed):

- `CanvasDisplayTest` — native-size portrait/landscape rendering and fast-mode placement,
  all levels, keypad input and serialized Canvas repaint scheduling with desktop shims.
- `EncounterPlacementTest` — opening distance and 60 stationary hard-mode ticks on all
  missions, plus safe rifle shots that detonate each barrel beside a regular enemy.
- `SoundPromptTest` — silent startup, sound choices and map navigation at both resolutions.
- `LanguageDifficultyTest` — language switching, legacy settings, map controls, classic stats, attacks and both model texture modes.
- `PolishTest` — soundtrack mapping, sprite visibility and clipping at both viewport sizes.
- `PickupTest` — 85 checks of the pickup table: each model id's effect, its HUD name and
  its `GOT …` message, heal/armour caps, ammo limits, weapon switching, the rifle's
  unlimited ammo, dry-weapon fallback and the three key pickups.
- `LevelItemTest` — loads all shipped levels and fails on any pickup whose model id
  has no name or is not active.
- `KeyPosTest` — green cards in industrial/future missions and gold keys in Egyptian/medieval missions.
- `PlatformJumpTest` — portal crossings, steps, jumping, landing, falls and ceilings.
- `test_campaign.py` / `CampaignRouteTest` — cell limits, connectivity, mandatory jumps,
  cell heights and actual movement through all enemy locations with key/door order.
- `DoorTest` — locked doors, their keys, line of sight, opening, reset and gold-key support.
- `MaskedWallTest` — real background through holes, collisions, and entity occlusion.
- `SkyDoorTest` — indoor ceilings stay below the sky at exterior doors at both resolutions.
- `CoveredPassageTest` — level-floor entrances, zero-thickness ceiling boundaries, locked doors and sky clipping in missions 5 and 9.
- `PitchedRoofTest` — all six M09–M10 roofs individually visible, sky-only clipping, interior/door occlusion and near clipping in both resolutions.
- `HipRoofGeometryTest` — exact 45-degree wall slopes, paired diagonal corner seams, low flat centres and complete roof coverage.
- `DecorationPlacementTest` — TABLE1 open sides and SWITCH01 open backs at supporting walls, visible fronts and working switches.
- `RoofStructureTest` — roof heights and outdoor boundaries across the campaign, plus 576 closed-courtyard views with indoor textures swapped to detect floating surfaces.
- `SarcophagusTest` — fan animation, switching, weapon immunity, player hazard and boss luring in both AI modes.
- `LavaTest` — contact damage, jumping, recovery to the bridge and death/reset.
- `PhantomTest` — switch gating, light visibility, weapon immunity, real boss chase and a spawn-to-finish movement run (other enemies removed, god mode).
- `NextMissionsTest` — missions 10–11 and 13–15 load, enemy damage, completion and reset in both AI modes.
- `FutureMissionTest` — missions 13–16: real key collection, locked-door blocking, jumps and reset with enemies removed.
- `TimeJudgeTest` — stun, heart visibility from four sides, all six weapons, recovery, death and victory transition; a route from spawn uses god mode and removes other enemies.
- `StatueModelTest` — wall-mounted statue placement, both rendered sides of the boss statue and the Sarcophagus model.
- `SphinxTest` — staged statue, guardian, weapon damage from both sides, occlusion and reset.
- `WeaponSpritesTest` — checks every weapon sprite at both viewport sizes, alpha,
  clipping and bobbing, source-render comparisons, frame timing and switching.

## Rebuilding the assets

The committed `res/` is complete, so this is only needed after editing
`tools/build_assets.py`. It reads the retail data, which is **not** in this repository:

```bash
# 1. retail Chasm data (CSM.BIN, 21.6 MB)
git clone --depth 1 https://github.com/Spastic-Dev/ChasmTheRift.git /tmp/ChasmTheRift
# 2. the C3B/BSP compiler and BMP4 helpers used by build_assets.py
git clone --depth 1 -b arena/019ff1eb-covertops3d-re \
    https://github.com/klaxons1/CovertOps3D-RE.git /tmp/CovertOps3D-RE
# 3. textures and sound effects are already in the repo (tex.zip, *.zip)
python3 tools/build_assets.py
./build.sh
```

`tools/build_assets.py` rebuilds the models, UI, sounds, industrial materials and
the sixteen authored C3B levels. To rebuild just the authored maps using the already
committed industrial materials (no `CSM.BIN` needed), run:

```bash
python3 tools/build_campaign.py
```

For the screenshot-based episode audit and known visual limitations, see
[`docs/architecture-reference.md`](docs/architecture-reference.md).

`C3D2_SCRIPTS` may point to the compiler's `scripts` directory; the default is
`/tmp/CovertOps3D-RE/scripts`. Map source and placements are in
`tools/campaign/levels.json`. Validation rejects disconnected cells, maps over 256
cells, inaccessible key/door sequences and an objective reachable without jumping. `C` grid cells
represent level-floor covered passages. The interior ceiling is 128 units high;
the outdoor sky boundary is also 128, so covered portals have no added ceiling thickness. Separate M09–M10 roof sidecars describe pitched roofs above the ceiling plane.
Optional `door_steps` divide the 96-unit doorway along its approach into
24/48/24-unit floor sectors at heights 6/12/18 between floors 0 and 24.
The middle tread is the single operating door. The campaign still validates
an independent mandatory jump elsewhere. Validation also rejects unsupported covered components,
markers enclosed by sky, and door cells without supporting jambs. `tools/build_assets.py` itself
still uses absolute paths (`ROOT_DIR = /home/user/Chasm`,
`CSM_BIN = /tmp/ChasmTheRift/CSM.BIN`); adjust them for other checkouts.

Models are packed in a fixed order: 0–10 monsters, 11–16 weapons in hand, 17–26
pickups, 27–29 red/green/gold keys, 30–35 props/projectiles, 36 cargo crate,
37 Sarcophagus, 38 fan switch, 39 fan, 40 boss statue, 41 Phantom light disc
42 Time Judge heart, 43 original VASE.3O, 44 original TABLE1,
and 45 original PALM.3O. Phantom switch/light and heart sidecar prop ids are
41/42/43 and resolve to mesh ids 38/41/42 respectively; vase/table/palm props
44/45/46 resolve to meshes 43/44/45. Vases replace the authored trees in the
medieval outdoor areas. The palm and its skin
are extracted from `CSM.BIN`; four palms stand in the Egyptian M05 outdoor
areas (M06–M08 have no sky cells in this campaign). Vases and palms use their
textures even in vertex-colour shading mode. The source palm is retained in
`found-models/PALM.3O`; `tools/build_assets.py` reads it from the archive.
Old `procs*.bin` files are not loaded or used by the custom maps.

## Controls (keypad)

| Key | Action |
|-----|--------|
| 2 / 8 | Forward / backward |
| 4 / 6 | Turn left / right |
| 1 / 3 | Strafe left / right |
| 5 | Fire |
| 7 / 9 | Previous / next weapon (only owned weapons are selectable) |
| * | Activate a nearby boss switch, or advance after all enemies are defeated |
| # | Level map (automap) toggle; the player is a triangle pointing where you face |
| 0 | Jump (including after clearing a level) |
| Left soft key | Pause menu |

The main menu's **CONTROLS & HELP** entry shows the same table on the device.

## Pickups and weapons

This is the table the port enforces since 2026-11-11. A pickup is one model in
`res/models.bin`; **the model id alone decides the 3D model, the effect and the HUD
message**, so the three can no longer disagree (the old bug: the `ARMOR3.3O` model gave a
"RIFT RIFLE" because `GameWorld` used an unrelated invented id list).

| id | model (`models.bin`) | HUD name | Effect |
|----|----------------------|----------|--------|
| 17 | `LIFE.3O` | MEDKIT | +20 HP, up to 100 |
| 18 | `BIGLIFE.3O` | MEGA HEALTH | +100 HP, up to 200 |
| 19 | `ARMOR3.3O` | BODY ARMOR | +200 armour, up to 200 |
| 20 | `HELMET1.3O` | HELMET | +100 armour, up to 200 |
| 21 | `BAG.3O` | AMMO PACK | Tops up every owned weapon (see below) |
| 22 | `W_RIFLE.3O` | SUPER SHOTGUN | Grants slot 2 +10 shells |
| 23 | `W_VCANO.3O` | VOLCANO | Grants slot 3 +50 rounds |
| 24 | `WDISK.3O` | BLADEGUN | Grants slot 4 +20 discs |
| 25 | `WCROSS.3O` | LASER CROSSBOW | Grants slot 5 +20 bolts |
| 26 | `W_GR.3O` | GRENADER | Grants slot 6 +5 grenades |
| 27 | `R_CARD.3O` | RED CARD | Opens red-card doors |
| 28 | `G_CARD.3O` | GREEN CARD | Opens green-card doors |
| 29 | `KEY.3O` | GOLD KEY | Opens gold-key doors in future past-era missions |

The effects are the `ACode` values of the original `CHASM.INF` `[3D_OBJECTS]` table
(102 life, 120 big life, 128 armour, 124 helmet, weapon pickups 2..6).
A pickup that cannot be used (medkit at full health, weapon already at its ammo cap,
ammo pack with nothing to refill) stays on the floor.

**Weapons** use the original Chasm order; the HUD shows the name of the slot in hand:

| Slot | HUD name | Model | Ammo cap | Behaviour |
|------|----------|-------|----------|-----------|
| 1 | RIFLE | `OGUN6.3O` | unlimited | Hitscan, 24 damage. The HUD shows `INF` |
| 2 | SUPER SHOTGUN | `RIF_H5.3O` | 50 | Hitscan, 52 damage, slow |
| 3 | VOLCANO | `V8H.3O` | 200 | Hitscan, fast, 18 damage |
| 4 | BLADEGUN | `DISK.3O` | 50 | Fires the saw-disc projectile |
| 5 | LASER CROSSBOW | `CROSS.3O` | 40 | Fires the energy-bolt projectile |
| 6 | GRENADER | `GR4.3O` | 50 | Fires a bolt that explodes on impact |

The player starts with the rifle only, as in Chasm (armour 0, no keys). If a weapon runs
dry the game switches back to the rifle instead of inventing ammo. An ammo pack adds
10 shells / 10 Volcano rounds / 20 discs / 10 bolts / 5 grenades to each owned weapon
(`CHASM.INF` `DAm`). Cards and the gold key are level-local and are cleared when a
new level loads. Collected keys are shown as coloured chips in the HUD.

## HUD and developer mode

- **Bottom strip, two rows:** HP / armour / ammo with icons from the original `NSTAT.CEL` art (`WICONS.CEL` for the ammo icon), then the name of the weapon in hand and the enemies still alive. The rifle shows `INF` ammo. The strip is sized from the device font (`16 px icons + font height + 2`) so the second row is not clipped.
- **MUSIC** and **SOUND FX** (pause menu, items 4 and 5): switch background music and sound effects on or off separately. Choices are saved. Turning SOUND FX off also skips the sound-effect work on each shot, which helps on slower phones.
- **DEV MODE** (pause menu): enables god mode and a compact FPS/X/Z overlay.
  An additional **DEVELOPER OPTIONS** pause entry appears while enabled; it
  independently enables angle, status, timings, geometry counters and model timings.
- Icons are editable PNGs in `res/open/graphics/hud`; the source asset compiler
  uses `res/hud_icons.bin` only as an intermediate to regenerate them.

## First-person weapon sprites

All six weapons in hand use pre-rendered, transparent sprites at both internal
resolutions (240×288 and 120×144); world pickups and enemies remain 3D. The
sprites are baked from the original full-resolution weapon atlases and existing
weapon models and shot animation in textured mode, so their appearance is independent of the model shading setting. Walking bob
and muzzle-flash effects are applied at runtime. After firing, the existing cooldown drives
shot/recoil frames and a short visual lowering/return for reload recovery. There is
no separate magazine, reload button or reload sound: ammunition, firing rate and
switching rules have not changed. The animation and timings are still frame-based.

Sprites are editable RGBA PNGs loaded on demand; only the current decoded frame is
cached. `res/weapon_sprites/` contains both resolutions and a text
offset table. Roughly half the shot frames are retained and held for two ticks;
firing and cooldown timing are unchanged. Edits to a PNG inside the JAR are used
after restarting the game.
To regenerate after editing weapon models/animation or `WEAPON_COOLDOWN`, install
Pillow for Python and run `tools/bake_weapon_sprites.sh /path/to/python`, then
`./build.sh`. The bake uses the offline `PolyRenderer3D.renderViewWeapon` method;
the in-game first-person path no longer invokes it. The bake uses source `res/`
models and textures, not the stripped runtime JAR. Phone appearance, memory use
and performance have not yet been verified on an actual device.

## Polygonal 3D render modes

Monsters, detached limbs, world pickups and props use `PolyRenderer3D` (no Z-buffer, painter's order). The first-person weapon is a pre-rendered sprite and does not change with these settings. Cycle the mode from the main menu or pause menu:

| Mode | HUD tag | Description |
|------|---------|-------------|
| VERTEX COLOR | VC | Gouraud-interpolated per-vertex colours (vertex painting) |
| FLAT | FL | One flat colour per polygon with directional shading |
| FLAT+VERTEX | FV | One colour per polygon: the average of its vertex colours |
| TEXTURE | TX | Affine texture mapping from the model's palette atlas (texel 0/255 uses the flat colour) |

**PERSPECTIVE: ON** enables slower perspective-correct model atlas interpolation
in TEXTURE mode. It is off by default (the earlier renderer already used affine
mapping). This affects world models only; it does not change walls, floors or the
pre-rendered first-person weapon sprites. It can reduce performance on feature phones.

A hit flashes the enemy with an additive red glow for a few ticks instead of overwriting its colours.

## Display and W595 performance profile

The renderer uses the actual Canvas dimensions in either orientation, with square
pixels and a single viewport framebuffer. It blits directly with `drawRGB` (no
software framebuffer scaling). A normal MIDP Canvas receives paint and keypad
events; the timer posts simulation work through `Display.callSerially`, then waits
for the repaint before the next frame. Any device-level display buffering is up to
the MIDP implementation.


The **OPTIONS** menu contains two independent controls (also available from Pause):

- **FAST PROFILE: ON** renders a viewport at half the screen area's width and
  height and selects **FLAT** model shading. It is displayed at native pixels,
  centered with black borders; there is no framebuffer scaling. Switching it off
  restores the previous shading and renders at the screen area's full resolution.
  Shading can still be changed independently while the profile is on. The profile,
  shading and flat-surface setting are saved in RMS; older saves remain readable.
- **FLAT FLOORS: ON** replaces textured floors and ceilings with a representative
  lit colour. It works in either profile; walls and the sky remain textured.

For profiling, turn on **DEV MODE** in the pause menu (it also enables god mode), then enable the desired counters in **DEVELOPER OPTIONS**.
While playing, the overlay updates about once per second with averages per sampled
frame. `L` = game logic, `R` = complete 3D world/models/effects, `B` = viewport
`drawRGB`, `P` = time waiting for the Canvas repaint (which includes painting),
all in milliseconds. `LEAF` counts
BSP leaves actually processed, `WALL` counts wall segments submitted from those
leaves (not necessarily visible), and `MODEL` counts world models submitted after the
coarse view test; it no longer includes the first-person weapon sprite. The FPS row also shows `FAST`/`FULL`
resolution and `SF` when flat surfaces are enabled. HUD drawing, other UI work, the frame
sleep, and profiler overhead are outside the component timings. Device clocks may
have coarse granularity, and repaint timing may not include display work queued by
the phone. The next row breaks down `R`: `V` = transforming world vertices;
`G` = BSP traversal, walls, floor/ceiling and their setup; `E` = sector entity pass,
including lookup, sorting, clip restoration and drawing models. The view weapon sprite and
some effects are included in `R` but not `E`. `Q~` estimates the lookup portion of
`E`: the one-time per-frame sector-bucket build plus a rotating quarter of leaf
lookups extrapolated to all processed leaves. `M~` samples one in four frames and
reports the average total for populated leaves after lookup: entity sorting/setup
and world model processing/drawing, excluding clip restoration and the view weapon.
`-` means the reporting interval had no sampled frame. Both estimates are noisy on
coarse clocks and are already part of `E`, not additional costs. `P` overlaps the
paint work rather than being a separate cost; rounding and different sample sets
mean the displayed components need not sum exactly.

All these timings include some instrumentation overhead. In particular, `Q~` adds
clock calls per sampled leaf, and `M~` times populated leaves on sampled frames,
so compare FPS with DEV MODE off when testing actual performance. FPS is measured over elapsed time, including the sleep. Movement and
game timers are still tied to frames.

For a useful comparison on the same device and build, disable music/SFX; stand at
one position and face the same direction for at least several seconds, note FPS and
all four timings/counters, then repeat with FAST on and optionally FLAT FLOORS on.
Repeat in a corridor, in a large view, and with several enemies. A desktop result is
not a substitute for the phone. On build b74c81a the user measured at X=-1776,
Z=-1200: TX FULL at 6° showed 5 FPS, R/G/E/Q~/S/D=149/71/56/2/6/7 ms,
85 leaves, 386 walls and 29 models; FL FAST at 12° showed 10 FPS,
63/29/30/1/9/6 ms and 85/386/31; FL FAST SF at 18° showed 10 FPS,
62/27/32/1/9/6 ms and 85/386/33. Views and model counts differ from prior
snapshots, so they do not isolate the portal and triangle changes. Early wall
rejection subsequently showed no FPS change according to the user on W595. After the scaling and bucket changes,
the user measured at
X=-1776, Z=-1200: TX FULL at 12° showed 5 FPS, R/G/E/Q~/S/D =
149/68/59/1/6/6 ms, 85 leaves, 386 walls and 32 models; FL FAST at 18° showed
9 FPS, 67/30/32/1/9/7 ms and 85/386/34; FL FAST SF at 25° showed 9 FPS,
69/27/37/3/9/6 ms and 85/386/36. These are snapshots at different angles, not a
controlled benchmark. In particular, Q~ is a noisy estimate and V rounded to 0–1 ms.
On the preceding build, the user measured at X=-1776,
Z=-1200: TEXTURE at 6° showed 5 FPS, R/G/E/Q~/S/D=149/68/59/6/24/6 ms,
85 leaves, 386 walls, 29 models; FLAT at 12° showed 8 FPS,
68/30/34/3/22/7 ms and 85/386/31; FLAT with flat floors at 18° showed 8 FPS,
67/28/35/8/22/7 ms and 85/386/33. All three displayed V=0 ms (rounded), which
does not mean zero cost. Resolution/profile cannot be inferred from those overlays.
The previous build was measured by the user at X=-1776, Z=-1200: TEXTURE at angle
353° showed 4 FPS, L/R/B/F=0/158/29/3 ms, 85 leaves, 386 walls, 23 models; FLAT
at 0° showed 8 FPS, 0/68/29/3 ms and 85/386/26; FLAT with flat floors at 6° showed
8 FPS, 0/66/29/4 ms and 85/386/26. Resolution/profile cannot be inferred from the
old overlay alone. These snapshots do not independently identify the cost of model
shading, resolution, vertex transforms or entity lookup.

PVS now conservatively rejects pairs only when immutable solid boundary segments
completely separate expanded sector bounding boxes and cover every possible ray
between them. The two-cell margin protects model extents in the shipped data; portals
are never considered occluders. This is intentionally conservative: the current levels
reject 1220/19044, 388/6889 and 2198/29584 sector pairs, respectively, so it will not
by itself eliminate most BSP work. The headless tests compare PVS on/off at multiple points and angles, but do not
prove that every camera position, moving entity or device is artifact-free. If wall
or entity pop-in appears, report the level, coordinates and direction.

The custom armour HUD icon is stored as 256 palette indices in
`tools/assets/hud_armor.idx`. `build_assets.py` uses it when regenerating
`res/hud_icons.bin` instead of replacing it with the old CEL crop.

## Performance notes

- Wall segments wholly outside a horizontal frustum side are rejected before the
  texture-length calculation, but only when both endpoints are at or in front of the
  near plane. Near-plane crossings retain the original clipping path. Boundary and
  random clipping comparisons and sampled world-frame comparisons check equivalence;
  the user reported no FPS change on W595; device visual testing is still useful.
- Empty portal columns skip perspective texture and lighting calculations when no
  upper or lower wall is drawn. Floor, sky and clip updates still run normally.
- FLAT model triangles advance fixed-point edges by addition per scanline, instead
  of recalculating them with long multiplication. Image equivalence is tested against
  the previous rasterizer; its individual W595 impact is not isolated.
- Active entities are grouped by BSP leaf once per frame before the entity pass,
  rather than scanning every entity array for every leaf. Per-type slot order is
  preserved, including equal-depth ties and the 96-entity leaf limit. `Q~` includes
  the bucket setup time, so old and new measurements can be compared approximately.

- Sound effects are played by a background audio worker with cached, pre-realized players. The frame loop never calls `Manager.createPlayer()` or `realize()`, which removed the shot micro-stalls on S60 / Sony Ericsson phones.
- Projectile weapons (BladeGun disc, Laser Crossbow bolt, Grenader grenade) damage only on impact (no duplicate hitscan).

## Prop collision

Static 3D props (explosive barrels, pharaoh statues, obelisks) block movement through simplified axis-aligned boxes. Each box's half-extents are the largest horizontal vertex offsets of the model, scaled with the renderer's model-to-world factor, and are stored in the entity sidecar (`>BhhBhh` per prop). The player is pushed out along the axis of least penetration. Monsters are pushed out the same way when they spawn or update inside a box, so a spawn on top of a barrel is recoverable. A chasing monster that is blocked by a box detours around it on one side for a fixed number of ticks, which avoids oscillating at the corner. Line of sight still ignores props. Player projectiles and hitscan shots now hit explosive barrels (see below).

## Explosive barrels

Barrels are prop model 30 (`BAREL1.3O`), one per `BAREL` object on the map. They are shot, not walked around: hitscan weapons take the nearest target (barrel or monster) in the crosshair, and player projectiles (bolts, saw-discs) stop on the first barrel they reach.

- **Hit points:** 40. Two rifle hits (24 each), three Volcano hits (18 each), or one Super Shotgun blast (52).
- **Blast:** when a barrel reaches 0 HP it explodes. Monsters and the player within 192 world units (two 96-unit cells) take `round(90 * (1 - d / 192))`, so 90 at the centre and 0 at the edge. Damage to the player goes through the normal armour rule. Blast damage has no line-of-sight check.
- **Chain:** every other barrel inside the blast takes the same damage. A barrel that reaches 0 HP explodes too, through a queue, so a chain is iterative and each barrel explodes once.
- **Feedback:** a blast plays the rocket sound and throws four gib particles. Each detonation draws a fireball at the barrel's position: it grows for six ticks, then shrinks and fades over ten ticks. If the player is inside the blast radius, the whole screen flashes warm for four ticks. The fireball is projected with the frame's camera and is not hidden by walls. A destroyed barrel stops colliding, is not drawn, and cannot be targeted.

The HP and blast values above are the values chosen for this port. They were not read from the original data. The blast uses the damage formula of the Chasm-Reverse engine (`DoExplosionDamage`), but its constants are not extracted from `CSM.BIN`. `GameWorld.BARREL_HP`, `BARREL_BLAST_DAMAGE` and `BARREL_BLAST_RADIUS` hold them.

## Levels and known limitations

| Mission | Authored layout | Cells | Sectors / walls | Enemies |
|---|---|---:|---:|---:|
| 1 | Outdoor yard, access office, service hall and raised catwalk | 158 | 20 / 82 | 6 |
| 2 | Guard post, outdoor approach, warehouse and cold-storage wing | 152 | 31 / 111 | 8 |
| 3 | Control room, underground access tunnel and turret/reactor rooms | 127 | 20 / 81 | 8 |
| 4 | Drain, service room, raised bridge and Sarcophagus arena | 118 | 8 / 37 | 6 |
| 5 | Dry riverbed, open ruins, key chamber and Egyptian tomb | 164 | 19 / 75 | 8 |
| 6 | Buried tunnels, key chamber, ledge and upper sanctuary | 132 | 16 / 64 | 9 |
| 7 | Crypt, lava pool and raised bridge, alcoves and burial rooms | 164 | 28 / 105 | 9 |
| 8 | Key crypt, raised ledge and statue guardian chamber | 140 | 15 / 59 | 7 |
| 9 | City streets, inn, library, temple and gate court | 170 | 17 / 73 | 8 |
| 10 | Fortress courtyard, raised key chamber and keep | 169 | 18 / 71 | 8 |
| 11 | Underground halls, raised key chamber and vault | 152 | 20 / 77 | 8 |
| 12 | Keep, key chamber, bridge and light-trap arena | 133 | 11 / 46 | 8 |
| 13 | Dimensional facility, raised card chamber and rift yard | 126 | 12 / 49 | 8 |
| 14 | Security hub, green/red key route and final chamber | 182 | 21 / 84 | 10 |
| 15 | Storage halls and green/red access-card route | 176 | 17 / 67 | 10 |
| 16 | Key chamber and Time Judge arena | 177 | 11 / 45 | 9 |

The designs are condensed interpretations, not replicas of the original layouts.
References include the [Power Station walkthrough](https://chasmtherift.fandom.com/wiki/The_Power_Station),
the [secrets guide](https://steamcommunity.com/sharedfiles/filedetails/?id=2875406792)
and the [episode playthrough](https://superadventuresingaming.blogspot.com/2015/11/chasm-rift-ms-dos.html).

Doors are simplified rising sectors: they open on proximity with the correct key and
stay open. Missions 4, 8, 12 and 16 have simplified boss encounters; original timers,
switches, moving wall traps, rain and other boss puzzles are not reproduced. The level 7 lava is an independently authored approximation. The freezer is a room layout, not a simulated temperature effect. The
masked fence is a thin, collision-blocking portal with binary transparent texels;
it allows sight and projectiles through. Automatic route tests remove enemies before
walking the path, so they do not replace combat or human playtesting. Performance,
memory and visual behaviour on a real phone have not been measured for these maps.
