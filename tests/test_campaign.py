#!/usr/bin/env python3
"""Validate authored grids and write an actual key-aware route for the Java harness."""
from collections import deque
from pathlib import Path
import sys
root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root/'tools'))
from build_campaign import (load_maps, validate, encode_entities, encode_roofs,
                            encode_platforms, sector_light_level)
levels = load_maps()
phantom_light_missions = {i+1 for i,level in enumerate(levels)
                          if any(p[0] == 42 for p in level.get('props', []))}
assert phantom_light_missions == {4,12}, ('Phantom boss-trap lights belong only on boss maps', phantom_light_missions)
for index, level in enumerate(levels, 1):
    assert encode_entities(level) == (root / ('res/levels/entities%d.bin' % index)).read_bytes(), ('stale entity sidecar', index)
    assert encode_roofs(level) == (root / ('res/levels/roofs%d.bin' % index)).read_bytes(), ('stale roof sidecar', index)
    assert encode_platforms(level) == (root / ('res/levels/platforms%d.bin' % index)).read_bytes(), ('stale platform sidecar', index)
# These layouts deliberately have distinct footprints; missions 13–16 put
# an access card across a lava channel with a moving ferry.
a = {(x,y) for y,row in enumerate(levels[11]['rows']) for x,c in enumerate(row) if c != '#'}
b = {(x,y) for y,row in enumerate(levels[12]['rows']) for x,c in enumerate(row) if c != '#'}
assert len(a ^ b) > 100, 'missions 12 and 13 have become too similar'
for index in range(12,16):
    level = levels[index]
    cells, spawn, _ = validate(level)
    required_key = 27 if index == 14 else 28
    target = next((x,y) for kind,x,y in level['items'] if kind == required_key)
    # Even with every door unlocked, no dry-land route reaches that key.
    seen, queue = {spawn}, deque([spawn])
    while queue:
        x,y=queue.popleft()
        for p in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
            if p in cells and p not in seen and level['rows'][p[1]][p[0]] != 'L':
                seen.add(p); queue.append(p)
    assert target not in seen, ('card bypasses ferry', index+1)
    assert len(level.get('moving_platforms', [])) >= 1
for index in (11,13,14,15):
    assert levels[index].get('stair_flights') and any(h==48 for x,y,h in levels[index]['height_overrides'])
broken = dict(levels[12]); broken['moving_platforms'] = [[4,8,8,9]]
try: validate(broken)
except AssertionError: pass
else: raise AssertionError('diagonal ferry accepted')
broken = dict(levels[11]); broken['stair_flights'] = [[11,4,0,-1,0]]
try: validate(broken)
except AssertionError: pass
else: raise AssertionError('staircase without matching landings accepted')
# The spawn/exit marker itself must not accidentally introduce a covered tile
# into an otherwise outdoor yard. These mutations reproduced the floating roofs.
for index, flag in ((0, 'sky_start'), (1, 'sky_start'), (8, 'sky_exit')):
    broken = dict(levels[index]); broken[flag] = False
    try:
        validate(broken)
    except AssertionError as exc:
        assert 'indoor marker surrounded by sky' in str(exc)
    else:
        raise AssertionError('floating marker roof accepted in mission %d' % (index+1))
# Reopening a side of the city gate removes its supporting jamb and would
# expose the roof as a free-standing canopy.
broken = dict(levels[8]); broken['rows'] = list(broken['rows'])
row = broken['rows'][16]; broken['rows'][16] = row[:17] + 'O' + row[18:]
try:
    validate(broken)
except AssertionError as exc:
    assert 'door missing supporting jambs' in str(exc)
else:
    raise AssertionError('unsupported gate accepted')
# Every authored roof rises at most half the 128-unit wall height.
for index, count in ((8,5), (9,3)):
    assert len(levels[index]['roofs']) == count
    assert all(r[-1] == 64 for r in levels[index]['roofs'])
broken = dict(levels[8]); broken['roofs'] = [[1,6,8,11,12,65]]
try: validate(broken)
except AssertionError: pass
else: raise AssertionError('roof taller than half a wall accepted')
# A roof must have enough room for two 45-degree slopes and their corner hips.
broken = dict(levels[8]); broken['roofs'] = [[6,6,7,8,12,64]]
try: validate(broken)
except AssertionError as exc: assert 'roof too narrow' in str(exc)
else: raise AssertionError('roof too narrow for its rise accepted')
# Roofs cannot cover outdoor walkable cells.
broken = dict(levels[8]); broken['roofs'] = [[1,6,10,11,12,64]]
try: validate(broken)
except AssertionError as exc: assert 'outdoor cell' in str(exc)
else: raise AssertionError('roof covers the street')
broken = dict(levels[8]); broken['roofs'] = levels[8]['roofs'] + [levels[8]['roofs'][0]]
try: validate(broken)
except AssertionError: pass
else: raise AssertionError('overlapping roofs accepted')
# Facade windows cannot be free-standing, indoor-facing or over a doorway.
for window in ([4,6,'w'], [4,6,'s'], [6,6,'e'], [4,6,'z']):
    broken = dict(levels[8]); broken['facade_windows'] = [window]
    try: validate(broken)
    except AssertionError: pass
    else: raise AssertionError('invalid facade window accepted: %r' % (window,))
broken = dict(levels[8]); broken['facade_windows'] = [[4,6,'e'],[4,6,'e']]
try: validate(broken)
except AssertionError: pass
else: raise AssertionError('duplicate facade window accepted')
# Reject exposed backs or misplaced table/switch anchors.
for index, kind in ((8,45),(11,41),(3,38)):
    broken = dict(levels[index]); broken['props'] = [list(p) for p in broken['props']]
    prop = next(p for p in broken['props'] if p[0] == kind)
    prop[3] = 0; prop[4] = 0
    try: validate(broken)
    except AssertionError: pass
    else: raise AssertionError('unbacked decoration accepted: %d' % kind)
# A wall statue must be flush against its backing wall and face the room.
for change in ('offset', 'angle'):
    broken = dict(levels[4]); broken['props'] = [list(p) for p in broken['props']]
    statue = next(p for p in broken['props'] if p[0] == 31)
    if change == 'offset': statue[4] = -30
    else: statue[5] = 0
    try:
        validate(broken)
    except AssertionError as exc:
        assert 'wall statue must face away from its support' in str(exc)
    else:
        raise AssertionError('invalid wall statue accepted: ' + change)
# Reject non-door stair positions and Egyptian props in the medieval episode.
for mode in ('bad_step', 'indoor_tree', 'medieval_obelisk'):
    broken = dict(levels[8]); broken['props'] = [list(p) for p in broken['props']]
    if mode == 'bad_step': broken['door_steps'] = [[10, 10]]
    elif mode == 'indoor_tree': broken['props'].append([44, 3, 12, 0, 0])
    else: broken['props'].append([32, 3, 12, 0, 0])
    try: validate(broken)
    except AssertionError: pass
    else: raise AssertionError('invalid architecture/prop accepted: ' + mode)
# Palms are restricted to Egyptian sky cells; roofed crypt levels stay indoors.
assert len([p for p in levels[4]['props'] if p[0] == 46]) == 4
for index in (5,6): assert not any(p[0] == 46 for p in levels[index].get('props', []))
assert sum(p[0] == 46 for p in levels[7]['props']) == 1
for index, pos in ((4, (14,9)), (8, (10,10))):
    broken = dict(levels[index]); broken['props'] = list(broken['props']) + [[46, *pos, 0, 0]]
    try: validate(broken)
    except AssertionError as exc: assert 'palms belong' in str(exc)
    else: raise AssertionError('palm accepted outside Egyptian sky')
# The Phantom encounter requires exactly three switches and an outdoor light.
phantom = levels[11]
for mode in ('missing_switch', 'missing_light', 'indoor_light'):
    broken = dict(phantom); broken['props'] = [list(p) for p in phantom['props']]
    if mode == 'missing_switch': broken['props'].remove(next(p for p in broken['props'] if p[0] == 41))
    if mode == 'missing_light': broken['props'].remove(next(p for p in broken['props'] if p[0] == 42))
    if mode == 'indoor_light':
        p = next(p for p in broken['props'] if p[0] == 42); p[1],p[2] = 12,15
    try:
        validate(broken)
    except AssertionError as exc:
        assert 'phantom' in str(exc), (mode, str(exc))
    else:
        raise AssertionError('invalid Phantom encounter accepted: '+mode)
# Final encounter cannot ship without its vulnerable heart.
judgebroken = dict(levels[15]); judgebroken['props'] = [p for p in levels[15]['props'] if p[0] != 43]
try:
    validate(judgebroken)
except AssertionError as exc:
    assert 'time judge must have one heart' in str(exc)
else:
    raise AssertionError('final encounter without heart accepted')
# Unlit enclosed areas stay dim; a nearby fixture creates a bright pool, and
# open sky/lava keep their ambient glow.
assert sector_light_level('industrial', '.', False, 10.5, 10.5, []) == 5
assert sector_light_level('industrial', '.', False, 4.5, 4.5,
                           [[4, 4, 15, 5]]) == 15
assert sector_light_level('industrial', '.', False, 7.5, 4.5,
                           [[4, 4, 15, 5]]) == 5
assert sector_light_level('industrial', '.', True, 10.5, 10.5, []) == 14
assert sector_light_level('future', 'L', False, 10.5, 10.5, []) == 13
for index, level in enumerate(levels, 1):
    lights = level.get('lights', [])
    assert lights, ('missing light sources', index)
    assert all(0 <= i <= 15 and 1 <= r <= 8 for x,y,i,r in lights), ('bad light source', index)
    cells, spawn, exit_ = validate(level)
    rows = level['rows']
    def is_sky(x,y):
        c = rows[y][x]
        return c in 'OQ' or (c=='S' and level.get('sky_start', False)) or (c=='E' and level.get('sky_exit', False))
    indoor = [p for p in cells if not is_sky(*p)]
    if indoor:
        assert any(rows[y][x] in 'DGRY' or (x,y) in {(lx,ly) for lx,ly,i,r in lights} for x,y in indoor), ('no indoor light', index)
    if any(c == 'L' for row in rows for c in row):
        assert any(rows[y][x] == 'L' for x,y,i,r in lights), ('lava without glow', index)
# MAP.01 follows the screenshot minimap's branched service corridors, outdoor
# generator court and separate control/turbine rooms while staying under 256 cells.
power = levels[0]
power_cells = sum(c != '#' for row in power['rows'] for c in row)
assert 220 <= power_cells <= 256, ('MAP.01 cell budget', power_cells)
assert sum(c in 'DGRY' for row in power['rows'] for c in row) >= 8, 'MAP.01 needs multiple gated room links'
assert sum(c == 'P' for row in power['rows'] for c in row) >= 3, 'MAP.01 turbine catwalk must require a jump'
assert len(power.get('fences', [])) >= 12, 'MAP.01 generator court lost its fence'
wall_slots = {r[4] for r in power['wall_regions']}
assert len(wall_slots) >= 10 and {21,23,30} <= wall_slots, 'MAP.01 room and lamp wall textures missing'
assert len({r[4] for r in power['floor_regions']}) >= 6, 'MAP.01 floors are too uniform'
assert len({r[4] for r in power['ceiling_regions']}) >= 4, 'MAP.01 ceilings are too uniform'
assert len(power['lights']) >= 10 and len(power['props']) >= 6, 'MAP.01 needs room lighting and industrial props'
# M02 follows the minimap's long north/south base spine, western entry wing,
# upper control ring, open east motor yard, and lower loading/cold-storage wing.
military = levels[1]
assert len(military['rows']) == 19 and all(len(row) == 28 for row in military['rows'])
military_cells = sum(c != '#' for row in military['rows'] for c in row)
assert 210 <= military_cells <= 256, ('M02 cell budget', military_cells)
assert military['rows'][13][3] == 'S' and military['rows'][14][25] == 'E'
assert military['rows'][12][11] == 'G' and military['rows'][14][22] == 'R'
assert military['rows'][12].count('P') >= 4, 'M02 raised loading bay must require a jump'
assert (28,8,12) in [tuple(item) for item in military['items']]
assert (27,20,14) in [tuple(item) for item in military['items']]
assert len(military['fences']) >= 2 and len(military['wall_regions']) >= 8
assert len(military['lights']) >= 12, 'M02 needs distinct yard, control, and warehouse light pools'
# M03 is re-traced from its supplied J2ME minimap and deliberately remains a
# rough 256-cell adaptation rather than a claim of exact MAP.06 recovery.
underground = levels[2]
underground_cells = sum(c != '#' for row in underground['rows'] for c in row)
assert underground_cells == 242 and underground_cells <= 256, ('M03 cell budget', underground_cells)
assert len(underground['rows']) == 22 and all(len(row) == 21 for row in underground['rows'])
assert sum(c in 'DGRY' for row in underground['rows'] for c in row) == 3
assert len({r[4] for r in underground['wall_regions']}) >= 6, 'M03 needs distinct room/corridor wall materials'
assert len({r[4] for r in underground['floor_regions']}) >= 6, 'M03 floors need room-specific materials'
assert len({r[4] for r in underground['ceiling_regions']}) >= 5, 'M03 ceilings need room-specific panels'
assert len(underground['lights']) >= 20 and len(underground['props']) >= 6, 'M03 needs equipment props and localized lights'
# M04 keeps its compact 118-cell sarcophagus route while separating the entry,
# shrine, connector, bridge and trap room into distinct material/light zones.
sarcophagus = levels[3]
sarcophagus_cells = sum(c != '#' for row in sarcophagus['rows'] for c in row)
assert sarcophagus_cells == 118 and sarcophagus_cells <= 256, ('M04 cell budget', sarcophagus_cells)
assert len({r[4] for r in sarcophagus['wall_regions']}) >= 6, 'M04 needs varied tomb and industrial walls'
assert len({r[4] for r in sarcophagus['floor_regions']}) >= 6, 'M04 rooms need distinct floors'
assert len({r[4] for r in sarcophagus['ceiling_regions']}) >= 6, 'M04 rooms need distinct ceiling panels'
assert len(sarcophagus['lights']) >= 20 and sum(p[0] == 42 for p in sarcophagus['props']) == 3, 'M04 needs localized lighting and luminous decor'
# M05 is a coarse minimap adaptation: the south river entrance opens through
# old ruins into the raised key room, the gold gate and a multi-wing tomb.
dead_river = levels[4]
dead_river_cells = sum(c != '#' for row in dead_river['rows'] for c in row)
assert dead_river_cells == 252 and dead_river_cells <= 256, ('M05 cell budget', dead_river_cells)
assert len(dead_river['rows']) == 22 and all(len(row) == 24 for row in dead_river['rows'])
assert dead_river['rows'][13][1] == 'S' and dead_river['rows'][12][12] == 'Y'
assert (29,13,5) in [tuple(item) for item in dead_river['items']] and dead_river['rows'][5][9] == 'D'
assert len({r[4] for r in dead_river['wall_regions']}) >= 4
assert len({r[4] for r in dead_river['floor_regions']}) >= 5
assert len({r[4] for r in dead_river['ceiling_regions']}) >= 5
assert len(dead_river['lights']) >= 20 and sum(p[0] == 42 for p in dead_river['props']) == 0
# M06 follows the archived labyrinth minimap with upper, side and southern crypt wings.
underdune = levels[5]
underdune_cells = sum(c != '#' for row in underdune['rows'] for c in row)
assert underdune_cells == 234 and underdune_cells <= 256, ('M06 cell budget', underdune_cells)
assert len(underdune['rows']) == 24 and all(len(row) == 24 for row in underdune['rows'])
assert underdune['rows'][14][2] == 'S' and underdune['rows'][2][8] == 'Y'
assert (29,12,8) in [tuple(item) for item in underdune['items']] and underdune['rows'][7][8] == 'D'
assert len({r[4] for r in underdune['wall_regions']}) >= 4
assert len({r[4] for r in underdune['floor_regions']}) >= 5
assert len({r[4] for r in underdune['ceiling_regions']}) >= 5
assert len(underdune['lights']) >= 20 and sum(p[0] == 42 for p in underdune['props']) == 0
# M07 keeps the lava crossing but expands it into an offset, multi-wing tomb maze.
tomb = levels[6]
tomb_cells = sum(c != '#' for row in tomb['rows'] for c in row)
assert tomb_cells == 248 and tomb_cells <= 256, ('M07 cell budget', tomb_cells)
assert len(tomb['rows']) == 24 and all(len(row) == 24 for row in tomb['rows'])
assert tomb['rows'][14][2] == 'S' and tomb['rows'][14][15] == 'Y'
assert (29,4,7) in [tuple(item) for item in tomb['items']]
assert sum(row.count('L') for row in tomb['rows']) >= 20 and sum(row.count('P') for row in tomb['rows']) >= 10
assert sum(row.count('D') for row in tomb['rows']) >= 3
assert len({r[4] for r in tomb['wall_regions']}) >= 4
assert len({r[4] for r in tomb['floor_regions']}) >= 8
assert len({r[4] for r in tomb['ceiling_regions']}) >= 8
assert len(tomb['lights']) >= 30 and sum(p[0] == 42 for p in tomb['props']) == 0
# M08 follows the archived map's separate west crypt, octagonal Sphinx hall,
# east court and undercroft while preserving the original boss encounter.
pharaohs = levels[7]
pharaoh_cells = sum(c != '#' for row in pharaohs['rows'] for c in row)
assert pharaoh_cells == 229 and pharaoh_cells <= 256, ('M08 cell budget', pharaoh_cells)
assert len(pharaohs['rows']) == 24 and all(len(row) == 24 for row in pharaohs['rows'])
assert pharaohs['rows'][7][22] == 'S' and pharaohs['rows'][8][2] == 'E'
assert (29,21,4) in [tuple(item) for item in pharaohs['items']]
assert sum(row.count('O') for row in pharaohs['rows']) >= 10
assert len({r[4] for r in pharaohs['wall_regions']}) >= 4
assert len({r[4] for r in pharaohs['floor_regions']}) >= 7
assert len({r[4] for r in pharaohs['ceiling_regions']}) >= 7
assert len(pharaohs['lights']) >= 18 and sum(p[0] == 42 for p in pharaohs['props']) == 0, 'M08 has no Phantom boss trap'
assert sum(m[0] == 12 for m in pharaohs['monsters']) == 1
assert sum(p[0] == 40 for p in pharaohs['props']) == 1
# M09 compresses the traced City of Dander minimap to a playable 21x21 city
# while keeping the west-start/east-exit route, old-quarter detour, temple and gate.
dander = levels[8]
dander_cells = sum(c != '#' for row in dander['rows'] for c in row)
assert dander_cells == 232 and dander_cells <= 256, ('M09 cell budget', dander_cells)
assert len(dander['rows']) == 21 and all(len(row) == 21 for row in dander['rows'])
assert dander['rows'][3][1] == 'S' and dander['rows'][20][20] == 'E'
assert dander['rows'][8][6] == 'D' and dander['rows'][16][18] == 'Y'
assert sum(row.count('Y') for row in dander['rows']) == 1
assert dander['rows'][7][6] == 'P' and dander['rows'][14][18] == 'P'
assert dander['facade_windows'] == [[4,6,'e'],[4,7,'e']]
assert len(dander['roofs']) == 5 and len(dander['wall_regions']) >= 5
assert (29,18,14) in [tuple(item) for item in dander['items']], 'temple gold key before the city gate'
assert (19,6,7) in [tuple(item) for item in dander['items']], 'old-quarter hidden armor cache'
assert (18,19,10) in [tuple(item) for item in dander['items']], 'inn lower-floor stash'
assert len(dander['monsters']) >= 12, 'M09 side routes need city defenders'
# The generated manifests must not use any actively assigned wall texture as a
# horizontal surface; also protect the deliberately chosen era-specific flats.
for name, slots in (('materials', (1,2)), ('egypt', tuple(range(1,15))), ('medieval', (1,2,3,4,5)), ('future', (1,2,4,5))):
    manifest = {}
    for line in (root/'res/textures/campaign'/ (name + '.c3m')).read_text().splitlines():
        if '=' in line:
            k,v = line.split('=',1); manifest[k] = v
    walls = {manifest['wall.%d' % n] for n in range(1,26)}
    floors = {manifest['flat.%d' % n] for n in slots}
    assert not walls & floors, (name, 'wall texture assigned to flat', walls & floors)
    for path in floors: assert (root/'res'/path.lstrip('/')).is_file(), path
    # Catch duplicated wall art even if copied under a new filename.
    wall_data = {(root/'res'/p.lstrip('/')).read_bytes() for p in walls}
    assert not any((root/'res'/p.lstrip('/')).read_bytes() in wall_data for p in floors), (name, 'wall art copied to flat')
# PYR12 is the original blue frieze and hieroglyph panel in the reference.
egypt_manifest = (root/'res/textures/campaign/egypt.c3m').read_text()
assert 'wall.4=/textures/campaign/egypt4.bmp' in egypt_manifest
assert 'wall.47=/textures/campaign/egypt_door.bmp' in egypt_manifest, 'Egyptian gates must use the wood-and-iron tomb door'
# Egypt's added floor/ceiling slots must be original desert stone, never the
# inherited episode-one metal panels or the future episode's chevrons.
egypt_flat_sources = {
    6: ('egypt_stone', 'F_0150.png'),
    7: ('egypt_sand_1', 'F_0153.png'),
    8: ('egypt_sand_2', 'F_0154.png'),
    9: ('egypt_sand_3', 'F_0155.png'),
    10: ('egypt_sand_4', 'F_0156.png'),
    11: ('egypt_rock_1', 'F_0157.png'),
    12: ('egypt_rock_2', 'F_0158.png'),
    13: ('egypt_rock_3', 'F_0159.png'),
    14: ('egypt_rock_4', 'F_0160.png'),
}
for slot, (stem, source_name) in egypt_flat_sources.items():
    expected = 'flat.%d=/textures/campaign/%s.bmp' % (slot, stem)
    assert expected in egypt_manifest, ('wrong Egyptian flat mapping', slot)
for slot in range(1,15):
    path = next(line.split('=',1)[1] for line in egypt_manifest.splitlines()
                if line.startswith('flat.%d=' % slot))
    assert path.startswith('/textures/campaign/egypt'), ('non-Egyptian flat in M05-M08', slot, path)
import tempfile, zipfile
from png_to_bmp4 import read_png, to_indexed_15, write_bmp4
with tempfile.TemporaryDirectory() as directory, zipfile.ZipFile(root/'tex.zip') as z:
    png = Path(directory)/'mural.png'; bmp = Path(directory)/'mural.bmp'
    png.write_bytes(z.read('PYR12   .png'))
    width,height,pixels = read_png(png)
    colors,indices = to_indexed_15(pixels)
    write_bmp4(str(bmp),width,height,colors,indices)
    assert bmp.read_bytes() == (root/'res/textures/campaign/egypt4.bmp').read_bytes(), 'mural differs from original PYR12'
    png.write_bytes(z.read('SARAYDOR.png'))
    width,height,pixels = read_png(png)
    colors,indices = to_indexed_15(pixels)
    write_bmp4(str(bmp),width,height,colors,indices)
    assert bmp.read_bytes() == (root/'res/textures/campaign/egypt_door.bmp').read_bytes(), 'tomb door differs from original wood-and-iron SARAYDOR'
    for slot, (stem, source_name) in egypt_flat_sources.items():
        png.write_bytes(z.read(source_name))
        width,height,pixels = read_png(str(png))
        sample = [pixels[(y*height//64)*width + x*width//64]
                  for y in range(64) for x in range(64)]
        colors,indices = to_indexed_15(sample)
        write_bmp4(str(bmp),64,64,colors,indices)
        actual = root/'res/textures/campaign'/(stem+'.bmp')
        assert actual.read_bytes() == bmp.read_bytes(), ('Egypt flat differs from original', slot, source_name)

# Guard the future episode against inheriting MAP.01's wooden flats, and
# keep the lava target separate from the mutable runtime animation frames.
future = (root/'res/textures/campaign/future.c3m').read_text()
for n, name in ((1,'future_floor'), (2,'future_ceiling'), (4,'future_metal'), (5,'future_grate')):
    assert 'flat.%d=/textures/campaign/%s.bmp' % (n,name) in future
for name in ('egypt','medieval','future'):
    text = (root/'res/textures/campaign'/(name+'.c3m')).read_text()
    assert 'anim.flat.39=40,41,42,43' in text
    assert all(('flat.%d=/textures/campaign/lava%d.bmp' % (40+i,i)) in text for i in range(4))
assert len({(root/'res/textures/campaign'/('lava%d.bmp'%i)).read_bytes() for i in range(4)}) == 4
with open('/tmp/chasm_campaign_paths.txt', 'w') as out:
    out.write(str(len(levels))+'\n')
    for level in levels:
        cells, start, goal = validate(level)
        rows = level['rows']
        keys = {(x,y):1 << (kind-27) for kind,x,y in level['items'] if 27 <= kind <= 29}
        required = {'R':1, 'G':2, 'Y':4}
        fences = set()
        for x,y,axis in level.get('fences',[]):
            a,b = ((x-1,y),(x,y)) if axis=='v' else ((x,y-1),(x,y))
            fences.add(frozenset((a,b)))
        blocked_props = ({(x,y) for kind,x,y,*rest in level.get('props', [])
                          if kind not in (38,39,41,42,43)}
                         if level['name'] in ('THE UNDERGROUND BASE', 'THE CURSE OF THE PHARAOHS')
                         else set())
        ferries = {}
        for x0,y0,x1,y1 in level.get('moving_platforms', []):
            dx=(x1>x0)-(x1<x0); dy=(y1>y0)-(y1<y0)
            a,b=(x0-dx,y0-dy),(x1+dx,y1+dy)
            ferries[a]=b; ferries[b]=a
        def route_to(initial, dest):
            parents, q = {initial:None}, deque([initial])
            found = None
            while q:
                state = q.popleft(); (x,y),mask = state
                if (x,y) == dest: found=state; break
                neighbours = [(x-1,y),(x+1,y),(x,y-1),(x,y+1)]
                if (x,y) in ferries: neighbours.append(ferries[x,y])
                for p in neighbours:
                    # Ferry edges connect the safe banks without intentional lava damage.
                    if p not in cells or p in blocked_props or rows[p[1]][p[0]] == 'L' or abs(cells[p]-cells[x,y])>24 or frozenset(((x,y),p)) in fences: continue
                    if required.get(rows[p[1]][p[0]],0) & ~mask: continue
                    nxt = (p,mask | keys.get(p,0))
                    if nxt not in parents: parents[nxt]=state; q.append(nxt)
            assert found is not None, ('no route',level['name'],dest)
            path=[]
            while found is not None: path.append(found); found=parents[found]
            return list(reversed(path))
        state=(start,0); route=[state]
        # Pick up keys first in designer order, then visit every enemy and objective.
        targets=[(x,y) for kind,x,y in level['items'] if 27 <= kind <= 29]
        targets += [(x,y) for kind,x,y in level['monsters']]+[goal]
        for target in targets:
            chunk=route_to(state,target)
            route.extend(chunk[1:]); state=chunk[-1]
        out.write(str(len(cells))+'\n')
        for (x,y),height in sorted(cells.items()): out.write('%d %d %d\n' % (x,y,height))
        out.write(str(len(route))+'\n')
        for (x,y),mask in route: out.write('%d %d %d %d\n' % (x,y,cells[x,y],mask))
        print('%s: %d cells, %d-step key-aware route through every enemy, jump required' % (level['name'],len(cells),len(route)))
