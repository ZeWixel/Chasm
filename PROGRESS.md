# Chasm J2ME — прогресс ветки `arena/ad38965a-chasm` (2026-11-11)

> **Ветка:** `arena/ad38965a-chasm` (от `ab6d63f`). Сборка `./build.sh` → `releases/ChasmTheRift.jar`.
> Ресурсы пересобраны из `CSM.BIN` (`python3 tools/build_assets.py`), т.к. в `CSM.BIN` есть
> `CHASM.INF` с настоящими `[3D_OBJECTS]`/`[WEAPONS]`.

## Remove unused first-person weapon assets from the JAR

- Keep weapon PNG frames intact; strip first-person model slots 11–16 and their
  PNG atlases from the runtime pack and editable JSON during staging, preserving
  all other model IDs and world weapon pickups. The full-resolution sources stay
  in the repository solely for offline sprite regeneration; the baker loads
  those source assets rather than the stripped runtime archive.
- Verify stripped records, JSON round trip, non-weapon byte identity, packaged
  sprite bytes and separate runtime/offline rendering in regression tests.

## Weapon sprite texture restoration

- The earlier model-atlas reduction halved four weapon textures before the sprites
  were baked; this was a visible, unnecessary quality loss. Restored all six
  weapon atlases from the original CSM.BIN (64 pixels wide), preserved the other
  models, and re-baked both sprite sizes. Texture and geometry resources remain
  editable. The fast viewport still uses 120×144 sprites; this is a separate
  display-resolution limitation, not texture atlas downsampling.
- Full source dimensions and hashes are regression-tested; the build pipeline
  now exempts the six weapon models from atlas reduction. The offline restore
  helper documents the source and permits reproducible asset recovery.

## First-person weapon sprite animation

- User has no feature phone at present and asked to pause optimisation, then replace
  first-person weapon models with pre-rendered shot/reload animation.
- Baked all six weapons from their existing textured 3D meshes and animation at both
  240×288 and 120×144 for every existing cooldown tick.
  Offline projection preserves original RGB/alpha; only the first-person path changes.
  `WeaponSprites` loads a single indexed frame on demand and clips its transparent
  pixels into the world buffer. World pickups and monsters remain 3D.
- Shot/recoil follows the existing ANI frames; the second part adds a small baked
  lowering/return as visual reload recovery. There is no magazine/reload control or
  reload sound in the current game, and ammo/cooldown/weapon damage stay unchanged.
  Slot-specific animation avoids carrying another weapon's flash across a switch.
- Generated 224 lossless frames (2,777,053 bytes before JAR compression) using
  `tools/bake_weapon_sprites.sh`; repeated generation matched every asset hash.
  `WeaponSpritesTest` checks all resources, transparency/clipping/bob, source-render
  equivalence for idle/first-shot, firing, switching and both viewport sizes. No real
  phone verification yet. Performance work remains paused per user request.

## W595: model-work profiling and HUD armour restoration

- User reports no FPS change from `62f2114` early wall rejection; no further wall
  optimisation attempted. Current data does not justify world-vertex optimisation.
- HUD armour art was inadvertently replaced in `c04034d` when resources were
  regenerated. Restored the exact 256 palette indices from `ab6d63f` and keep them
  in `tools/assets/hud_armor.idx`; the asset generator uses that source, while HP
  and ammo retain their existing CEL crops. Tests cover source hash, packing and
  HUD loading. A full asset regeneration reproduced the restored icon.
- DEV overlay now displays `M~`: time in populated sectors after lookup, including
  sort/setup and world model rendering, sampled across all such sectors on one in
  four frames, averaged over sampled frames. It is part of `E`, excludes weapon,
  lookup and clip restoration, and is not a pure rasterizer timer. A dash means no
  sampled frame in the reporting interval. Clock granularity, profiling overhead and
  differing frame samples make it approximate; this build is not yet tested on W595.
- The next optimisation should be selected after measuring `M~` together with `E`
  and `Q~`, not by treating the new metric as proof of a specific inner-loop cost.

## W595: early wall frustum rejection

- Photos of `b74c81a` at X=-1776/Z=-1200: TX FULL (6°) 5 FPS,
  R/G/E/Q~/S/D=149/71/56/2/6/7 ms and leaves/walls/models 85/386/29;
  FL FAST (12°) 10 FPS, 63/29/30/1/9/6 and 85/386/31; FL FAST SF (18°)
  10 FPS, 62/27/32/1/9/6 and 85/386/33. Angles and model counts differ from
  the preceding snapshots, so individual changes cannot be credited reliably.
- Reject segments wholly outside a side plane before texture-length calculation
  only when both endpoints are on or in front of the near plane; crossings use
  the original clipping path. No deliberate visual change. User reported no FPS change.
- The direct reference test checks 104,978 boundary/random cases in both viewport
  sizes, including near-plane and side-plane edges and integer extremes (excluding
  overflowed MIN_VALUE deltas unsupported by the original fastHypot); 11,858 are
  early-reject candidates. 1,448 sampled world frames also match the old path.

## W595: geometry and flat-model follow-up

- On `ea45aff`, user measured X=-1776/Z=-1200: TX FULL (12°) 5 FPS,
  R/G/E/Q~/S/D=149/68/59/1/6/6 ms and leaves/walls/models 85/386/32;
  FL FAST (18°) 9 FPS, 67/30/32/1/9/7 and 85/386/34; FL FAST SF (25°)
  9 FPS, 69/27/37/3/9/6 and 85/386/36. Q~ is an estimate; views differ.
  Scaling is much lower than the preceding snapshots (22–24 ms), with estimated
  lookup around 1–3 ms. World vertex transform rounded to 0–1 ms.
- Empty portal columns no longer compute perspective wall-texture coordinates
  or wall light unless an upper/lower wall is drawn; all span/clip updates remain.
- FLAT model triangles advance their edge positions incrementally using the same
  fixed-point slopes and reset at the middle vertex. No deliberate visual change.
- Reference images match across 1,448 world/portal comparisons and 12,000 synthetic
  flat triangle cases. The later phone snapshots above do not isolate its impact.

## W595: measured scaling and entity lookup optimisation

- Latest device images at X=-1776/Z=-1200: TX, angle 6°, 5 FPS,
  R/G/E/Q~/S/D 149/68/59/6/24/6 ms, 85/386/29 leaves/walls/models; FL,
  angle 12°, 8 FPS, 68/30/34/3/22/7, 85/386/31; FL with flat floors,
  angle 18°, 8 FPS, 67/28/35/8/22/7, 85/386/33. V rounded to 0 ms in all.
  The old overlay does not show the selected resolution.
- Scaling reuses repeated rows and has 1× and 2× horizontal paths; 32,404 size
  combinations are pixel-identical to the original nearest-neighbour formula.
- Entity slots are grouped per leaf every frame, preserving category/index order;
  tests compare the reference renderer, movement/activation, depth ties and the
  96-entity cap. Q~ includes bucket setup plus sampled/extrapolated lookups.
- World vertex transforms remain unchanged: measured V rounded to zero. This build
  has not been tested on W595, so actual FPS and visual correctness remain unverified.
  DEV overlay now displays FAST/FULL and SF, allowing unambiguous comparisons.

## W595 measurements: detailed profiling

- User photos at X=-1776 Z=-1200: TX 4 FPS, L/R/B/F 0/158/29/3 ms,
  leaves/walls/models 85/386/23; FL 8 FPS, 0/68/29/3, 85/386/26; FL with
  flat surfaces 8 FPS, 0/66/29/4, 85/386/26. Angles 353°, 0°, 6° respectively.
  Old overlay does not indicate resolution, so the impact of shading and resolution
  cannot be distinguished. A zero logic time does not prove zero cost.
- Extended DEV overlay with V (world vertex transform), G (BSP/walls/flats),
  E (entity pass), Q~ (estimated scan subset of E), and S/D (scaling/drawRGB).
  Q~ samples a rotating quarter of leaves and extrapolates; timestamps have overhead
  and coarse clocks introduce noise. New profiler build has not been tested on W595.
- No vertex-transform or entity-lookup optimisation yet: the old measurements do not
  isolate their costs. RenderProfileTest checks that profiling preserves pixels.

## W595: PVS, profiler and fast profile

- PVS: conservative solid-boundary separation with a two-cell model margin in
  `tools/pvs.py`; rebuilt C3B. Rejected pairs L1 1220/19044, L2 388/6889,
  L3 2198/29584. It is a small conservative improvement, not portal-beam PVS.
- DEV MODE displays per-frame average logic, 3D, scale/drawRGB, flush timings and
  processed leaf/wall/model counts. The clock is coarse and timings omit HUD/sleep.
- FAST PROFILE: 120×144 internal rendering and FLAT shading; optional FLAT FLOORS;
  settings persisted, old saves supported. See README for on-device comparison.
- PVS compared on/off at 24,192 point/angle/shading combinations; resolution toggles,
  shading modes, flat surfaces and existing pickup tests pass headlessly. Not run on
  W595 yet; vertex transformation/entity lookup optimizations await device measurements.

## Исправлено: предметы, оружие, ключи (главная задача)

**Корень бага.** `models.bin` пакует пикапы в порядке оригинальных `.3O` (17 `LIFE.3O`,
18 `BIGLIFE.3O`, 19 `ARMOR3.3O`, 20 `HELMET1.3O`, 21 `BAG.3O`, 22 `W_RIFLE.3O`,
23 `W_VCANO.3O`, 24 `WDISK.3O`, 25 `WCROSS.3O`, 26 `W_GR.3O`, 27–29 карты), а
`GameWorld.checkItemPickups()` трактовал те же id как выдуманный список (17 медкит,
18 броня, 19 rifle, 20 shotgun, 21 chaingun ammo, 22 crossbow, 23 saw, 24 crossbow ammo,
25 saw ammo, 26 megazapper). Отсюда «подхожу к броне — получаю Rift Rifle» и т.п.
Имена оружия тоже были с номерами слотов (`"1:RIFT RIFLE"`), из-за чего сообщение
склеивалось в `GOT1:RIFT RIFLE`.

**Что сделано:**
- `GameWorld.applyItemPickup(modelId)` — единая таблица «модель → эффект → имя».
  Эффекты взяты из `CHASM.INF [3D_OBJECTS]` (`ACode`): life +20/100, biglife +100/200,
  armor3 +200, helmet1 +100, оружейные пикапы 2..6 = слоты 2..6, ключи 141/142/143.
  Медкит при полном HP, полный боезапас, пустой ammo pack и уже взятый ключ не
  подбираются (остаются лежать).
- `ITEM_NAMES[17..29]` + override `ITEM_*` через `TextTable`; сообщение теперь
  `HUD_GOT_PREFIX + " " + имя` (по умолчанию `GOT MEDKIT`, без `GOT1:`).
- Оружие переименовано в оригинальный арсенал: RIFLE, SUPER SHOTGUN, VOLCANO,
  BLADEGUN, LASER CROSSBOW, GRENADER (порядок `CHASM.INF [WEAPONS]`).
  Слоты 3/4 больше не перепутаны: 3 = BladeGun (`DISK.3O`, `PROJ_DISK`, `SFX_SAW`),
  4 = Laser Crossbow (`CROSS.3O`, `PROJ_BOLT`, `SFX_CROSSBOW`).
- Винтовка без боезапаса (как в оригинале), HUD показывает `INF`; при пустом
  боезапасе текущего оружия `fireWeapon()` переключает на винтовку и **не**
  выдумывает патроны (`ammo[0] = 15` удалено).
- Стартовый инвентарь как в Chasm: только винтовка, броня 0. Лимиты патронов из
  `[WEAPONS] Limit` (`WEAPON_AMMO_LIMIT`), ammo pack добавляет `DAm` каждому
  имеющемуся оружию.
- Ключи: `hasRedKey/hasGreenKey/hasBlueKey`, чипы R/G/B в правом верхнем углу 3D-вида.
- HUD: высота нижней панели считается по шрифту (`16 + font.getHeight() + 2`),
  вторая строка (имя оружия/враги) больше не обрезается снизу.

**Данные (`tools/build_assets.py`)**
- `CHASM_TO_LOCAL_ITEM` переписан по настоящей таблице: id 1→22, 2→23, 3→24, 4→25,
  5→26, 8..13 и 15→21 (ящики патронов; 14 `omine1` — мины, оружие не портировано), 23→19 (броня), 24→20 (шлем), 26→17 (life),
  27→18 (biglife). Неизвестные id (артефакты chojin/shield/invis, мины, dummy) больше
  не превращаются в аптечки — пропускаются (для них нет моделей в порте).
- Ключи в оригинале — статические `.3O` с `ACode` 141/142/143 из `#newobjects`
  (`RESOURCE.XX`), а не item-id. Парсер `#newobjects` (поля `GoRad Shad BObj BMPz AC
  Blw BLmt SFX BSfx File Ani`) добавлен, ключи кладутся в `valid_items` **первыми**,
  поэтому лимит предметов их не режет. Проверено: L1 `G_CARD` (28) в (390,2172),
  L2 `KEY` (27) в (-96,1026), L3 `KEY` (27) в (-1224,192), все в достижимых клетках.
- Синтетические «essential_items» добавляются только если такого предмета в карте нет
  (раньше L2 получал по 2–3 копии одного оружия).
- Замечание: старый парсер искал секцию `;Models`, которой в retail `RESOURCE.XX` нет
  (там `#newobjects`), поэтому `raw_props`/ступени/потолки никогда не срабатывали.
  Мёртвый парсер удалён, `mfname` берётся из `#newobjects`, так что теперь работают и
  реальные пропсы (бочки/статуи/обелиски), и эвристики ступеней (`cell_floor_step`) и
  низких потолков (`cell_ceil_low`).

**Проверка** (`./tests/run_tests.sh`, JDK8 и заглушки J2ME из `build.sh`, без устройства):
`PickupTest` — 85 проверок модели/эффекта/имени/сообщения/лимитов/переключения/винтовки;
`LevelItemTest` грузит все 3 уровня (32/48/40 предметов), проверяет, что у каждого id
есть имя, он активен, и что в уровне есть все 5 оружий, броня, шлем, mega health,
медкит, патроны и ключ;
`KeyPosTest` — в каждом уровне ровно один ключ в настоящем секторе (L1 green 28,
L2/L3 red 27). Всё зелёное.

---

## Второй заход (та же ветка): полнее уровни, приоритет предметов

- **Лимит клеток 256 → 1024** (`compile_chasm_map_to_c3b(..., max_cells=1024)`).
  Уровни компилировались из четверти карты: 23/51/35 секторов и 97/210/150 стен.
  Теперь 138/83/172 секторов, 507/338/721 стен, `bsp_err=0`, c3b 28/17/39 КБ,
  JAR 1 086 433 Б. Монстры 21/24/24 (кап 24), предметы 32/48/40.
  Устройство/эмулятор не проверялись: если на телефоне не хватит памяти или FPS,
  вернуть `max_cells=256` (одна константа на уровень) — данные пересоберутся.
- **Приоритет предметов**: сначала ключи, затем по одному реальному экземпляру каждого
  обязательного типа (5 оружий, броня, шлем, mega health, медкит, патроны), только
  потом остальные реальные предметы карты и, если типа в карте нет вообще, синтетический
  в центре сектора. Так кап 48 больше не может выкинуть оружие: раньше при полном наборе
  карты L1/L2/L3 оставались без части арсенала.
- **Реальные пропсы/ступени**: `mfname` теперь из `#newobjects`, поэтому `raw_props`
  (бочки, статуи, обелиски/пальмы) попадают в уровень со своих координат (до 16 на
  уровень), а не только 8 синтетических; ступени/низкие потолки снова применяются.
- `README.md` обновлён (сектора/стены/предметы, лимит 48, таблица уровней).
- **Найдено, не исправлено (геометрия).** Открытость клетки определяется только
  `floors < 62`, а wall-объекты идут лишь в текстуры рёбер секторов. Клетки, где есть
  wall-объект и при этом floor-текстура (MAP.01 323, MAP.05 156, MAP.06 556), попадают
  в `visited` и компилируются как пол — часть внутренних стен оригинала отсутствует,
  комнаты сливаются. **Тупик:** исключение таких клеток из `visited` (с запасным
  спавном) сжимает уровни до 11/4/5 секторов — wall-объект это отрезок внутри открытой
  клетки, а не твёрдая клетка. Правильный путь — строить геометрию по концам отрезков
  стен (`c00..c11` в записи стены) и проверять коллизии на уровне под-клеток, а не
  маской клеток.

---

# Chasm J2ME — прогресс ветки `arena/3c5b53b8-chasm` (2026-10-28)

> **Ветка:** `arena/3c5b53b8-chasm` · **статус:** `pr_open` · **HEAD:** `f94b01d` (поверх `1f1f292 Merge PR #2`) · **JAR:** `releases/ChasmTheRift.jar ~2.36 MB` + `ChasmTheRift.jad`
> Сборка: `./build.sh` (JDK8 + LLM-J2ME-SUITE, ProGuard, preverifier). Ресурсы: `python3 tools/build_assets.py && ./build.sh`.

Этот файл — единственная точка входа для новой сессии. `SESSION_NOTES.md` (2026-10-27) и `MISSING_RESOURCES.md` — черновики, их содержимое ниже консолидировано.

---

## Эволюция задачи

**Итерация 2026-10-27 (камера=игрок, враги 0/255, BMP 12,12,16→скайбокс) — выполнено:**
- Камера опущена до уровня глаз: `PLAYER_HEIGHT_OFFSET = 40<<16 = 2621440` (`GameWorld:758/762`), было `740k≈11.29u` обрезало голову (`scrY -13`). `MONG/JOKER/VIKING h 89/91/94px` теперь влезают в `winH132 Y32-121`.
- Прозрачность врагов `PNG modelType 0..10 th 891-989` с `alpha0` (texel 0/255) — `PolyRenderer3D` `transparentTexHoles` для `Model0 211v / Model7 193v / Model10 199v`, оружие `14/15` (Crossbow/Saw).
- Скайбокс: `build_assets.py` `BMP 12,12,16` больше не `0,0,0`, `CustomMaterialSet first16Colors` маска `1<<idx`, `PortalRenderer` раньше пропускал прозрачные texels → «небо плывёт», теперь `getSkyboxColorForWallHole` с `viewAngle = doubleAngle + playerAngle<<1` рисует цилиндр `64x128` на каждый `screenY`.

**Итерация 2026-10-28 (предметы, враги, турель, взрыв, PNG):**
> Пользователь: «подойдя к модельке брони подбираю патроны для Rift Rifle, а к снарядам Crossbow — Megazapper… имена врагов были перепутаны… турель ведёт себя не как турель. Добавь взрыв как у бочки от снаряда Megazapper. Прозрачность на всех png, не только враги+Crossbow.»

Все 4 пункта закрыты в `f94b01d`.

---

## Что сделано 2026-10-28 — детали

### 1) Предметы: `checkItemPickups` переписан на `modelId`
**Баг:** `t=itemType%8` давал wrap. Дамп `models.bin` world-pickup моделей 17-29 (`/tmp/item_tex/17..29_ITEM*.png 64x26..646`):
| modelId | tex H | что на картинке | старый `t%8` → что давал | правильно |
|---|---|---|---|---|
| 17 | 26 | medkit | t0 medkit ok | **17 medkit +25HP** |
| 18 | 252 | armor vest зелёный | t1 armor ok | **18 armor +25** |
| 19 | 563 | Rifle | t? weapon ok | **19 Rifle w0** |
| 20 | 646 | Shotgun | | **20 Shotgun w1** |
| 21 | 79 | small box Chaingun ammo | `21%8=5→w3 Crossbow` | **21 Chaingun ammo w2** |
| 22 | 508 | Crossbow | t6? ok | **22 Crossbow w3** |
| 23 | 325 | Saw Launcher | | **23 Saw w4** |
| 24 | 53 | Disk Crossbow ammo | `24%8=0→Medkit` | **24 Crossbow ammo w3** |
| 25 | 205 | Saw discs ammo | `25%8=1→Armor` | **25 Saw ammo w4** |
| 26 | 347 | Megazapper | `26%8=2→Chaingun` | **26 Megazapper w5** |
| 27-29 | 112 | keys red/green/blue | | ignore / +5 ammo |

Также GIF-доказательства: `frame_gif-20261028-090509.png 36f 356x469` — на брони-модели (model 18) всплывает `GOT1:RIFT RIFLE`; `frame_gif-20261028-090749.png 63f 360x462` — `5:SAW LAUNCHER` корректен, но Crossbow→Megazapper подтверждён дампом выше. Список `essential_items [22,23,24,25,26,17,19,21,18,20]` усугублял wrap.

**Фикс `GameWorld.java:882`:**
```java
int modelId = itemModelId[i];
if (modelId==17 && health>=100) continue;
if (modelId==17) health=min(100,h+25)
else if (18) armor=min(100,a+25)
else if (19) weaponOwned[0]=true ammo[0]+=15 curWeapon max
else if (20) w1
else if (21) ammo[2]+=15 // Chaingun ammo
else if (22) w3 Crossbow
else if (23) w4 Saw
else if (24) ammo[3]+=8  // Crossbow ammo Disk
else if (25) ammo[4]+=8  // Saw discs
else if (26) w5 Megazapper
else if (27-29) keys
else fallback t%8
```
Имена врагов `MONSTER_NAMES` уже были исправлены (MONG/STRATOS/SCORPION/TURRET/FAUST/ZOMBIE/…), перепроверены — порядок совпадает с `models.bin: MONGF,WMAN,SPIDER,TT_TOWER,FAUST1,DEADMAN1,PANT1,JOKER6,SCELET3,LION4,VIKING4`.

### 2) Враги: турель стационарна
`GameWorld.updateMonsters` — `MSTATE_CHASE` шагание `tryMonsterStep/detour` теперь `if (dist>44<<16 && monType!=3)`. Для `monType==3 TURRET`:
```java
} else if (monType[m]==3) { // idle sway while targeting
  monFrameA = (tick>>4)&1; monFrameB=(A+1)&1; monInterp=(tick&15)<<4;
}
```
Турель только поворачивает `monAngle=angleToPlayer` + стреляет, не преследует. `ENEMY_AGGRESSIVE`/`SIMPLE` visibility `900/380` и `chaseDist 320/150` сохранены и уже исправлены (агрессивность не инвертирована).

Набор врагов на 1-3 уровнях — из `MAP.01/05/06` через `build_assets.py` → `entities*.bin` → `GameWorld` spawn; враги 0/255 прозрачность уже в `f94b01d` первом этапе.

### 3) Megazapper взрыв как у бочки
`fireWeapon` w5: `PROJ_BOLT dmg85 speed12`. Раньше `damageMonster(m,85)` точечно. Теперь:
- `updateProjectiles`: `isMegazapper = projFromPlayer && projDamage==85`
- `!hasLineOfSight(...)` → `triggerMegazapperBlast(projX,projZ)` вместо просто `active=false`
- hit check: `if(mon||barrel in hitRadius) → triggerMegazapperBlast(nx,nz)`
- `triggerMegazapperBlast(cx,cz)` (после `spawnBlastFx` в `GameWorld:660`): `SFX_ROCKET + spawnBlastFx + 4*PROJ_GIB`, damage barrels в `BARREL_BLAST_RADIUS 192` с `blastDamage=90*(R-d)/R` (центр 90, край 0), queue chain `blastQueue[]` как `detonateBarrel`, затем monsters + player в том же радиусе (`blastFlashTimer=BLAST_FLASH_TICKS` + `damagePlayer`). Полная копия логики бочки, без требования `BARREL_MODEL` в центре.

### 4) Прозрачность всех PNG-текстур
Было только `ENT_MONSTER/LIMB` + weapons `14/15`. Теперь:
- `PolyRenderer3D.renderViewWeapon`: `needTransparent = weaponModel!=null && texData!=null` (любое из 11-16, не только 14/15).
- `renderSectorEntities`: `ENT_ITEM/PROP/PROJ` обёрнуты `wasTrans = transparentTexHoles; transparentTexHoles = model.texData!=null; renderWorldModel(); transparentTexHoles=wasTrans;` — все world-пикапы, бочки, снаряды (пользователь дорисует дыры alpha0).

---

## Камера / скайбокс / стены (сохранено с 2026-10-27)

- `PLAYER_HEIGHT_OFFSET 40<<16` vs `740k` — голова не обрезается, ноги влезают.
- `build_assets.py` `12,12,16` помечены прозрачными (раньше `0,0,0`), `PortalRenderer.getSkyboxColorForWallHole` — цилиндр, `viewAngle doubleAngle`.
- Стены `16/64/128` строго (проверка `CustomMaterialSet:218`), без автопада `32→64` (был `scaleBmpHeight32To64`, откачен по решению пользователя — ломает `adjustedTextureOffsetY=height-wallHeight`). Если понадобится 32px — вернуть код из `6951998`.

---

## Сборка и проверка

```bash
python3 tools/build_assets.py   # только при смене MAP/FLOORS/PROCESS/CEL
./build.sh                      # → releases/ChasmTheRift.jar (2359976 B) + .jad
unzip -l releases/ChasmTheRift.jar | grep -E "level|models.bin|open/"
```
Текущие уровни: `level1.c3b 4640 (MAP.01 ~23 сектора) / level2 10615 (MAP.05 ~51) / level3 7342 (MAP.06 ~35)` + `entities*.bin 267/368/272` + `procs*.bin 907/1145/1570` — L4 удалён (level4.c3b/procs4/entities4). `models.bin 1430564` (11 монстров 0-10 + 6 оружий 11-16 + pickups 17-29 + props 30-38).

Верификация 2026-10-28: `pip3 install Pillow && python dump GIF every5 + models.bin extract 17..29` → `/tmp/item_tex/*.png`, `/tmp/gif_gif-20261028-*-f015/f020.png` — скриншоты подборов сверены с таблицей выше.

---

## Файлы — что где лежит

| Путь | Что | Зачем |
|---|---|---|
| `src/chasm/GameWorld.java` | `checkItemPickups` switch modelId, `updateMonsters` TURRET guard, `updateProjectiles`+`triggerMegazapperBlast`, `detonateBarrel`/`blast*` | геймплей |
| `src/chasm/PolyRenderer3D.java` | `transparentTexHoles` для всех `weapons` + `ENT_ITEM/PROP/PROJ` | прозрачность |
| `src/chasm/PortalRenderer.java` | `getSkyboxColorForWallHole` | небо |
| `src/chasm/CustomMaterialSet.java` | `first16Colors 1<<idx`, `Wall height 16/64/128` | скайбокс/стены |
| `tools/build_assets.py` | `max_cells=256`, `save_rgb_as_bmp4` magenta→0, `compile_chasm_map_to_c3b` | уровни |
| `res/levels/*.c3b/*.bin` | 3 уровня C3B1 BSP-portal | данные |
| `res/models.bin` + `res/open/textures/{monsters,weapons}/*.png` | 11+6+~15 моделей, атласы 64×th | модели |
| `/tmp/item_tex/17..29.png` `/tmp/gif_*_f*.png` | дампы 2026-10-28 | отладка, не в git |

Игнорируемые артефакты снапшота: `.cache`, `build`, `node_modules`, `dist`, `__pycache__` + креды `.git/config`.

---

## Ошибки и тупики — не повторять

- `git push fb3a723/8e991fa non-fast-forward` — `merge-base 1f1f292≠e8ab719`, `commit` от `1f1f292` вместо `b57e8d5`; правило: `fetch+reset --hard origin/arena/3c5b53b8-chasm` перед edit.
- Полный `resample` любых высот — отклонён, ломает `PortalRenderer adjustedTextureOffsetY`.
- `palette.txt/README.txt` в `res/open/` — удалены, палитра остаётся в `res/pal.bin`.
- `res/open/L4/materials.c3m`, `entities4/level4/procs4` — удалены (L4 тестовая комната).

---

## Внешние источники

- https://moddingwiki.shikadi.net/wiki/Chasm:_The_Rift — CSM/MAP/FLOORS/CEL
- https://github.com/Panzerschrek/Chasm-Reverse map_loader — MapWall 11B 64×64
- https://github.com/ZeWixel/Chasm/blob/main/EDITDAT.zip — 4.5M `git show origin/main:EDITDAT.zip` → LEVELA/B/C MAP/FLOORS/RESOURCE/GFX CEL/3D (L4-L6 тестовые 1 сектор)
- gh api `88cfaffa` `da17d5c` — патч дверей до отката

---

## Что дальше

- Preview снова режет — править только `camH` в `ChasmCanvas` (+20-40k), не `winH/gap/topY`.
- Кастом-стены 32px — вернуть `scaleBmpHeight32To64` из `6951998`.
- Полный порт: добыть retail `MAP.02-04,07-16` + `FLOORS` (отсутствуют в CSM.BIN/EDITDAT.zip), доделать `shoot`/`light`/`playani`/`waitout`/`death`, CEL→BMP4 с альфой для заборов, звуки `LEVEL*/SOUND/*.WAV`.


- Sector lighting is baked from authored `lights` in `tools/campaign/levels.json`: daylight, lava glow, door lamps and room lights create contrast. Weapon sprites use the same palette exposure curve, so they darken in dark sectors and brighten under muzzle flash.
- MAP.01 was reshaped from the user's mini-map reference into a 245-cell branched power station: fenced outdoor generator court, distinct brick/control/turbine/service rooms, locked connectors and a mandatory raised catwalk. Added region-specific wall/floor/ceiling slots (including lit wall panels), 12 room/court lights and industrial props while retaining the 256-cell limit.
