#!/usr/bin/env python3
"""Compile the hand-authored campaign grids into C3B and entity sidecars.

Requires CovertOps3D-RE's scripts directory in C3D2_SCRIPTS (defaults to the
same /tmp checkout as build_assets.py). No retail MAP geometry is used.
"""
import json
import os
from pathlib import Path
import struct
import sys
import tempfile
import zipfile
from collections import deque

ROOT = Path(__file__).resolve().parents[1]
from pvs import build_pvs
from png_to_bmp4 import read_png, to_indexed_15, write_bmp4

SCALE = 96
PLATFORM = 24
SUBDIVISIONS = 12
MICRO = SCALE // SUBDIVISIONS  # 8 units: exact 64/128-wide doors
INDOOR_CEILING = 128
OUTDOOR_CEILING = INDOOR_CEILING  # sky has no artificial solid rim above rooms


def is_sky(level, x, y):
    c = level['rows'][y][x]
    return c in 'OQ' or (c == 'S' and level.get('sky_start', False)) or (c == 'E' and level.get('sky_exit', False))


def load_maps():
    return json.loads((ROOT / 'tools/campaign/levels.json').read_text())


def validate(level):
    rows = level['rows']
    assert rows and all(len(row) == len(rows[0]) for row in rows)
    assert all(c in '#.POSEDGRYQLC' for row in rows for c in row)
    cells = {(x, y): (PLATFORM if c in 'PQ' else 0)
             for y, row in enumerate(rows) for x, c in enumerate(row) if c != '#'}
    overrides = level.get('height_overrides', [])
    assert len(overrides) == len({(x,y) for x,y,h in overrides}), 'duplicate floor override'
    for x,y,h in overrides:
        assert (x,y) in cells and rows[y][x] not in 'DGRYL' and h in (0,24,48), 'invalid floor override'
        cells[x,y] = h
    flights = level.get('stair_flights', [])
    assert len(flights) == len({(x,y) for x,y,dx,dy,base in flights}), 'duplicate staircase'
    for x,y,dx,dy,base in flights:
        assert (x,y) in cells and rows[y][x] == '.' and abs(dx)+abs(dy)==1 and base in (0,24), 'invalid staircase'
        assert cells.get((x-dx,y-dy)) == base and cells.get((x+dx,y+dy)) == base+24, 'stairs need matching landings'
        assert (x-dy,y+dx) not in cells and (x+dy,y-dx) not in cells, 'stairs need side walls'
        cells[x,y] = base+12
    steps = level.get('door_steps', [])
    assert len(steps) == len({tuple(p) for p in steps}), 'duplicate door step'
    for x,y in steps:
        assert (x,y) in cells and rows[y][x] in 'DGRY', 'step must be a door'
        neighbours = [cells.get((x+dx,y+dy)) for dx,dy in ((-1,0),(1,0),(0,-1),(0,1))]
        assert PLATFORM in neighbours and 0 in neighbours, 'step needs lower and upper landings'
        cells[x,y] = 12
    assert 0 < len(cells) <= 256
    for marker in 'SE':
        for y,row in enumerate(rows):
            for x,c in enumerate(row):
                if c != marker or is_sky(level, x, y): continue
                neighbours = [(x+dx,y+dy) for dx,dy in ((-1,0),(1,0),(0,-1),(0,1)) if (x+dx,y+dy) in cells]
                assert len(neighbours) < 2 or not all(is_sky(level, *p) for p in neighbours), 'indoor marker surrounded by sky'
    # Covered components need structural support at an adjacent solid wall;
    # stray indoor start/exit cells inside a courtyard otherwise become floating roofs.
    covered = {p for p in cells if not is_sky(level, *p)}
    while covered:
        start = next(iter(covered)); covered.remove(start)
        pending = [start]; supported = False
        while pending:
            x,y = pending.pop()
            for nx,ny in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                if (nx,ny) not in cells:
                    supported = True
                elif (nx,ny) in covered:
                    covered.remove((nx,ny)); pending.append((nx,ny))
        assert supported, 'unsupported covered component'
    # Door cells form openings through a wall, not free-standing roof panels.
    # Solid cells on opposite sides are the jambs supporting the lintel.
    for y,row in enumerate(rows):
        for x,c in enumerate(row):
            if c not in 'DGRY': continue
            solid = lambda p: p not in cells
            assert (solid((x-1,y)) and solid((x+1,y))) or (solid((x,y-1)) and solid((x,y+1))), 'door missing supporting jambs'
    # Region materials let hand-authored maps use distinct room/corridor art.
    for x0,y0,x1,y1,tex in level.get('wall_regions', []):
        assert 0 <= x0 <= x1 < len(rows[0]) and 0 <= y0 <= y1 < len(rows)
        if level.get('theme') == 'medieval':
            assert 20 <= tex <= 22
        else:
            assert 1 <= tex <= 45
        assert any((x,y) in cells for y in range(y0,y1+1) for x in range(x0,x1+1))
    for field in ('floor_regions', 'ceiling_regions'):
        for x0,y0,x1,y1,tex in level.get(field, []):
            assert 0 <= x0 <= x1 < len(rows[0]) and 0 <= y0 <= y1 < len(rows)
            assert 1 <= tex <= 38
            assert any((x,y) in cells and not is_sky(level,x,y)
                       for y in range(y0,y1+1) for x in range(x0,x1+1))
    # Decorative shutters lie on a solid street-facing house wall. They are
    # opaque texture panels, not portals or changes to the collision mesh.
    windows = level.get('facade_windows', [])
    assert len(windows) == len({tuple(w) for w in windows}), 'duplicate facade window'
    directions = {'w': (-1, 0), 'e': (1, 0), 'n': (0, -1), 's': (0, 1)}
    for x, y, side in windows:
        assert level.get('theme') == 'medieval' and side in directions
        dx, dy = directions[side]
        assert (x, y) in cells and is_sky(level, x, y), 'window must face a street'
        assert (x+dx, y+dy) not in cells, 'window needs a solid wall'
        inside = (x+2*dx, y+2*dy)
        assert inside in cells and not is_sky(level, *inside) and rows[inside[1]][inside[0]] not in 'DGRY', 'window needs a house behind the wall'
    # Roofs are authored separately from walkable geometry. The rectangular
    # footprint includes solid house walls, never outdoor walkable cells.
    roofs = level.get('roofs', [])
    assert len(roofs) <= 16, 'too many roofs'
    roof_faces = 0
    for roof in roofs:
        assert level.get('theme') == 'medieval' and len(roof) == 6
        x0,y0,x1,y1,eave,rise = roof
        assert 0 <= x0 < x1 <= len(rows[0]) and 0 <= y0 < y1 <= len(rows)
        assert 0 <= eave <= 24 and 16 <= rise <= INDOOR_CEILING // 2
        footprint = [(x,y) for y in range(y0,y1) for x in range(x0,x1) if (x,y) in cells]
        assert footprint and all(not is_sky(level,*p) for p in footprint), 'roof covers an outdoor cell'
        # Four 45-degree slopes and eight corner triangles surround a flat
        # centre at the requested height. Count exactly the runtime faces.
        width=(x1-x0)*SCALE; length=(y1-y0)*SCALE
        assert width >= 2*rise and length >= 2*rise, 'roof too narrow for slopes'
        nx=(width-2*rise+95)//96; nz=(length-2*rise+95)//96
        roof_faces += 4*(nx+nz) + 8 + 2*nx*nz
        if eave:
            eave_z=(length+2*eave+95)//96; eave_x=(width+95)//96
            roof_faces += 4*(eave_z+eave_x)
    assert roof_faces <= 768, 'roof face limit exceeded'
    for i, a in enumerate(roofs):
        for b in roofs[i+1:]:
            assert a[2] <= b[0] or b[2] <= a[0] or a[3] <= b[1] or b[3] <= a[1], 'overlapping roof footprints'
    # A thin fence is a portal boundary, not a solid cell; it still blocks movement.
    fence_edges = set()
    for x,y,axis in level.get('fences', []):
        assert axis in ('v','h')
        a,b = ((x-1,y),(x,y)) if axis == 'v' else ((x,y-1),(x,y))
        assert a in cells and b in cells and cells[a] == cells[b], 'invalid fence'
        fence_edges.add(frozenset((a,b)))
    for marker in 'SE':
        assert sum(row.count(marker) for row in rows) == 1
    spawn = next((x,y) for y,row in enumerate(rows) for x,c in enumerate(row) if c == 'S')
    exit_ = next((x,y) for y,row in enumerate(rows) for x,c in enumerate(row) if c == 'E')
    for entries, allowed in ((level['monsters'], range(15)), (level['items'], range(17,30))):
        assert len(entries) <= 48
        for kind,x,y in entries:
            assert kind in allowed and (x,y) in cells and (x,y) not in (spawn, exit_)
            assert rows[y][x] not in 'DGRY', 'pickup or monster inside door'
    assert len(level['monsters']) <= 24
    props = level.get('props', [])
    tracks = level.get('moving_platforms', [])
    assert len(tracks) <= 4 and len(props) + len(tracks) <= 24, 'too many props or platforms'
    for x0,y0,x1,y1 in tracks:
        assert (x0 == x1) != (y0 == y1), 'platform track must be straight'
        dx = (x1>x0)-(x1<x0); dy = (y1>y0)-(y1<y0)
        length = abs(x1-x0)+abs(y1-y0)
        assert length >= 2, 'platform track too short'
        for n in range(length+1):
            x,y=x0+dx*n,y0+dy*n
            for p in ((x,y),(x-dy,y+dx),(x+dy,y-dx)):
                assert p in cells and rows[p[1]][p[0]] == 'L', 'platform track needs a three-cell-wide lava channel'
        assert cells.get((x0-dx,y0-dy)) == 24 and cells.get((x1+dx,y1+dy)) == 24, 'platform track needs raised banks'
    assert len(props) <= 24
    for prop in props:
        assert len(prop) in (5,6)
        kind,x,y,ox,oz = prop[:5]
        angle = prop[5] if len(prop) == 6 else (6 if kind == 38 else 2 if kind in (39,40) else 0)
        assert kind in (30,31,32,36,38,39,40,41,42,43,44,45,46) and (x,y) in cells and rows[y][x] not in 'DGRY'
        assert 0 <= angle < 8
        if kind == 44: assert level.get('theme') == 'medieval' and is_sky(level, x, y), 'vases belong in medieval outdoor cells'
        if kind == 46: assert level.get('theme') == 'egypt' and is_sky(level, x, y), 'palms belong in Egyptian outdoor cells'
        if kind == 32: assert level.get('theme') != 'medieval', 'Egyptian obelisk in medieval level'
        if kind == 31:
            # FARAON's open back extends 3 world units along local +Y.
            # Anchor it flush to a solid north/south wall and face into the room.
            assert ox == 0 and ((oz == -45 and angle == 4 and (x,y-1) not in cells) or
                                (oz == 45 and angle == 0 and (x,y+1) not in cells)), 'wall statue must face away from its support'
        elif kind == 45:
            # TABLE1 has open +X and +Y sides, both backed by solid walls.
            assert ((ox,oz,angle) == (-34,-34,4) and (x-1,y) not in cells and (x,y-1) not in cells) or \
                   ((ox,oz,angle) == (34,34,0) and (x+1,y) not in cells and (x,y+1) not in cells), 'table open sides need a solid corner'
        elif kind in (38,41):
            # SWITCH01's missing back is local +Y=0; keep its anchor just
            # inside the sector, with the textured front facing the room.
            assert abs(ox) <= 30 and ((oz == -47 and angle == 4 and (x,y-1) not in cells) or
                                       (oz == 47 and angle == 0 and (x,y+1) not in cells)), 'switch open back needs a solid wall'
        else:
            assert abs(ox) <= 30 and abs(oz) <= 30
    # A fan encounter has exactly one non-solid switch and one fan, and a boss.
    for kind in (38, 39):
        assert sum(p[0] == kind for p in props) == (1 if any(m[0] == 11 for m in level["monsters"]) else 0)
    assert sum(m[0] == 11 for m in level["monsters"]) <= 1
    assert sum(m[0] == 12 for m in level['monsters']) <= 1
    assert sum(p[0] == 40 for p in props) == sum(m[0] == 12 for m in level['monsters']), 'statue and guardian must be paired'
    lights = level.get('lights', [])
    assert len(lights) <= 64, 'too many light sources'
    assert len({(x,y) for x,y,i,r in lights}) == len(lights), 'duplicate light source'
    for x,y,intensity,radius in lights:
        assert (x,y) in cells, 'light source outside level'
        assert 0 <= intensity <= 15 and 1 <= radius <= 8, 'invalid light source'
    phantom_count = sum(m[0] == 13 for m in level['monsters'])
    assert phantom_count <= 1
    assert sum(p[0] == 41 for p in props) == 3 * phantom_count, 'phantom needs three switches'
    assert sum(p[0] == 42 for p in props) >= phantom_count, 'phantom needs one light marker'
    if phantom_count:
        sky_lights = [p for p in props if p[0] == 42 and is_sky(level,p[1],p[2])]
        assert sky_lights, 'phantom light must be open to sky'
        light = sky_lights[0]
        assert len({(p[1],p[2]) for p in props if p[0] == 41}) == 3, 'switches must be distinct'
    judge_count = sum(m[0] == 14 for m in level['monsters'])
    assert judge_count <= 1
    assert sum(p[0] == 43 for p in props) == judge_count, 'time judge must have one heart'
    def reach(step):
        # States include collected keys. A locked door may never serve as the
        # only route to its own key. Pickups are collected on entering a cell.
        key_at = {(x,y): 1 << (kind-27) for kind,x,y in level['items'] if 27 <= kind <= 29}
        required = {'R': 1, 'G': 2, 'Y': 4}
        seen, q = {(spawn, 0)}, deque([(spawn, 0)])
        while q:
            (x,y), mask = q.popleft()
            for p in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                if p not in cells or abs(cells[p]-cells[x,y]) > step or frozenset(((x,y),p)) in fence_edges:
                    continue
                if required.get(rows[p[1]][p[0]], 0) & ~mask:
                    continue
                state = (p, mask | key_at.get(p, 0))
                if state not in seen:
                    seen.add(state); q.append(state)
        return {p for p,mask in seen}
    assert len(reach(PLATFORM)) == len(cells), 'unreachable cell or key/door deadlock'
    assert exit_ not in reach(16), 'objective can be reached without a jump'
    return cells, spawn, exit_


def build_materials():
    # Preserve real alpha from a Chasm fence PNG. C3B walls use RGB 12,12,16
    # as the transparent palette colour instead of BMP alpha.
    outdir = ROOT / 'res/textures/campaign'
    outdir.mkdir(parents=True, exist_ok=True)
    # Use the full-height original brick artwork for the main wall and the
    # formerly transparent grille slot; the latter looked like a broken
    # exterior wall when assigned to a solid indoor surface.
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        brick_raw = zf.read('BRICKW.png')
        raw = zf.read('FENC_2  .png')
        door_raw = zf.read('DOOR3.png')
    with tempfile.NamedTemporaryFile(suffix='.png') as temp:
        temp.write(brick_raw); temp.flush()
        bw, bh, brick_pixels = read_png(temp.name)
    brick_colors, brick_indices = to_indexed_15(brick_pixels)
    brick_path = ROOT / ('res/textures/assets/original/original_BRICKW_%dx%d_2e0e4ac4d56aec2a.bmp' % (bw, bh))
    brick_path.parent.mkdir(parents=True, exist_ok=True)
    write_bmp4(str(brick_path), bw, bh, brick_colors, brick_indices)
    brick_resource = '/textures/assets/original/' + brick_path.name
    with tempfile.NamedTemporaryFile(suffix='.png') as temp:
        temp.write(raw); temp.flush()
        w,h,pixels = read_png(temp.name)
    colors,indices = to_indexed_15(pixels)
    bmp = outdir/'fence.bmp'
    write_bmp4(str(bmp),w,h,colors,indices)
    data = bytearray(bmp.read_bytes()); data[54:58] = bytes((16,12,12,0)); bmp.write_bytes(data)
    with tempfile.NamedTemporaryFile(suffix='.png') as temp:
        temp.write(door_raw); temp.flush()
        w,h,pixels = read_png(temp.name)
    # Keep the original door tile's 64x128 proportions; do not stretch it to
    # match the custom map's wider doorway geometry.
    colors,indices = to_indexed_15(pixels)
    write_bmp4(str(outdir/'door.bmp'),w,h,colors,indices)
    source_lines = (ROOT/'res/textures/L1/materials.c3m').read_text().splitlines()
    source_lines = [(line.split('=',1)[0] + '=' + brick_resource)
                    if line.startswith(('wall.1=', 'wall.42=')) else line
                    for line in source_lines]
    source = '\n'.join(source_lines) + '\n'
    (outdir/'materials.c3m').write_text(source + 'wall.46=/textures/campaign/fence.bmp\n'
                                       + 'wall.47=/textures/campaign/door.bmp\n')
    # Egyptian stone textures from the same shipped texture archive. Keep the
    # normal door/fence mappings and all renderer material IDs intact.
    egypt_files = ['PYR1.png', 'PYR2.png', 'P_STON1.png', 'P_FAR1  .png', 'PYR12   .png']
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        for i, name in enumerate(egypt_files):
            with tempfile.NamedTemporaryFile(suffix='.png') as temp:
                temp.write(zf.read(name)); temp.flush()
                w,h,pixels = read_png(temp.name)
            assert w in (64, 128) and h in (64, 128)
            colors, indices = to_indexed_15(pixels)
            write_bmp4(str(outdir/('egypt%d.bmp' % i)),w,h,colors,indices)
        # Tomb doors use the original wood-and-iron SARAYDOR panel, not the
        # generic steel utility door used by the industrial episode.
        with tempfile.NamedTemporaryFile(suffix='.png') as temp:
            temp.write(zf.read('SARAYDOR.png')); temp.flush()
            w,h,pixels = read_png(temp.name)
        colors, indices = to_indexed_15(pixels)
        write_bmp4(str(outdir/'egypt_door.bmp'),w,h,colors,indices)
    # Dedicated horizontal surfaces, selected from the F_ flat texture atlas.
    # Never reuse architectural wall art as a floor or indoor ceiling.
    flat_files = {'egypt_floor': 'F_0003.png', 'egypt_ceiling': 'F_0215.png',
                  'egypt_stone': 'F_0150.png',
                  # Keep every extra Egyptian material slot on the same
                  # desert/stone palette. The previous inherited stock slots
                  # exposed industrial metal panels and sci-fi chevrons in M05-M07.
                  'egypt_sand_1': 'F_0153.png', 'egypt_sand_2': 'F_0154.png',
                  'egypt_sand_3': 'F_0155.png', 'egypt_sand_4': 'F_0156.png',
                  'egypt_rock_1': 'F_0157.png', 'egypt_rock_2': 'F_0158.png',
                  'egypt_rock_3': 'F_0159.png', 'egypt_rock_4': 'F_0160.png',
                  'medieval_ground': 'F_0151.png',
                  'medieval_ceiling': 'F_0215.png', 'medieval_wood_ceiling': 'F_0221.png',
                  'medieval_wood': 'F_0002.png',
                  'medieval_stone': 'F_0045.png',
                  'future_floor': 'F_0195.png', 'future_ceiling': 'F_0163.png',
                  'future_metal': 'F_0206.png', 'future_grate': 'F_0164.png',
                  'platform': 'F_0090.png'}
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        for output, name in flat_files.items():
            with tempfile.NamedTemporaryFile(suffix='.png') as temp:
                temp.write(zf.read(name)); temp.flush()
                w,h,pixels = read_png(temp.name)
            rgba = [pixels[(y*h//64)*w + x*w//64] for y in range(64) for x in range(64)]
            colors, indices = to_indexed_15(rgba)
            target = ROOT/'res/platform.bmp' if output == 'platform' else outdir/(output+'.bmp')
            write_bmp4(str(target),64,64,colors,indices)
    egypt = (outdir/'materials.c3m').read_text().splitlines()
    for i,line in enumerate(egypt):
        if line.startswith('wall.'):
            num=int(line.split('=')[0][5:])
            if num == 47:
                # The tomb's keyed doors use the original wood-and-iron panel.
                egypt[i]='wall.47=/textures/campaign/egypt_door.bmp'
            elif 1 <= num <= 25:
                egypt[i]='wall.%d=/textures/campaign/egypt%d.bmp' % (num, 4 if num == 4 else num % 4)
        elif line.startswith('flat.'):
            num=int(line.split('=')[0][5:])
            egypt_flats = {
                1: 'egypt_floor', 2: 'egypt_ceiling',
                3: 'egypt_stone', 4: 'egypt_stone', 5: 'egypt_stone',
                6: 'egypt_stone', 7: 'egypt_sand_1', 8: 'egypt_sand_2',
                9: 'egypt_sand_3', 10: 'egypt_sand_4', 11: 'egypt_rock_1',
                12: 'egypt_rock_2', 13: 'egypt_rock_3', 14: 'egypt_rock_4',
            }
            if num in egypt_flats:
                egypt[i]='flat.%d=/textures/campaign/%s.bmp' % (num, egypt_flats[num])
    # Original cracked lava, with four cyclic scroll frames. Keep the animation
    # target separate from its frames: the runtime mutates the target sprite.
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        with tempfile.NamedTemporaryFile(suffix='.png') as temp:
            temp.write(zf.read('F_0231.png')); temp.flush()
            w,h,pixels = read_png(temp.name)
    rgba = [pixels[(y*h//64)*w + x*w//64] for y in range(64) for x in range(64)]
    colors, indices = to_indexed_15(rgba)
    for frame, (dx,dy) in enumerate(((0,0), (4,2), (6,0), (4,-2))):
        shifted = [indices[((y+dy)%64)*64 + (x+dx)%64]
                   for y in range(64) for x in range(64)]
        write_bmp4(str(outdir/('lava%d.bmp' % frame)),64,64,colors,shifted)
    lava_lines = ['flat.39=/textures/campaign/lava0.bmp'] + [
        'flat.%d=/textures/campaign/lava%d.bmp' % (40+i, i) for i in range(4)]
    lava_lines.append('anim.flat.39=40,41,42,43')
    egypt.extend(lava_lines)
    (outdir/'egypt.c3m').write_text('\n'.join(egypt)+'\n')
    # Medieval city masonry, timber, bookshelves and an iron gate from tex.zip.
    medieval_files = ['CASTLE01.png', 'HOME128.png', 'GROUND1.png',
                      'BOOKS1  .png', 'OLD128_1.png', 'CASTLE02.png', 'DUNGATE.png']
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        for i, name in enumerate(medieval_files):
            with tempfile.NamedTemporaryFile(suffix='.png') as temp:
                temp.write(zf.read(name)); temp.flush()
                w,h,pixels = read_png(temp.name)
            assert w in (64, 128) and h in (64, 128)
            colors, indices = to_indexed_15(pixels)
            write_bmp4(str(outdir/('medieval%d.bmp' % i)),w,h,colors,indices)
    # One 96-unit facade panel: 16 units of timber, the 64-pixel original
    # shutter, then another 16. Pad to 128 for the power-of-two wall sampler.
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        originals = []
        for name in ('HOME128.png', 'HOME_WIN.png'):
            with tempfile.NamedTemporaryFile(suffix='.png') as temp:
                temp.write(zf.read(name)); temp.flush()
                originals.append(read_png(temp.name))
    (bw,bh,base), (ww,wh,window) = originals
    assert (bw,bh,ww,wh) == (128,128,64,128)
    panel = list(base)
    for y in range(128):
        panel[y*128+16:y*128+80] = window[y*64:(y+1)*64]
    colors, indices = to_indexed_15(panel)
    write_bmp4(str(outdir/'medieval_window.bmp'),128,128,colors,indices)
    # Low-colour authored clay shingles, echoing the roof seen in M09. Unlike
    # the shutter panel this pattern is not an original recovered roof atlas.
    palette = [(0,0,0)] + [(54+8*i, 26+5*i, 15+3*i) for i in range(15)]
    shingles = []
    for y in range(64):
        row = y//8
        for x in range(64):
            xx = (x + (row%2)*8) % 16
            shade = 7 + ((x//16 + row*3) % 3)
            if y%8 == 0 or xx == 0: shade = 2
            elif y%8 == 1 or xx == 1: shade = 5
            elif y%8 == 6: shade = 11
            shingles.append(shade)
    write_bmp4(str(outdir/'medieval_roof.bmp'),64,64,palette,shingles)
    medieval = (outdir/'materials.c3m').read_text().splitlines()
    for i,line in enumerate(medieval):
        if line.startswith('wall.'):
            num = int(line.split('=')[0][5:])
            if 1 <= num <= 25:
                texture = {20:3, 21:4, 22:5}.get(num, num % 2)
                medieval[i] = ('wall.23=/textures/campaign/medieval_window.bmp' if num == 23 else
                               'wall.24=/textures/campaign/medieval_roof.bmp' if num == 24 else
                               'wall.%d=/textures/campaign/medieval%d.bmp' % (num, texture))
            elif num == 47:
                medieval[i] = 'wall.47=/textures/campaign/medieval6.bmp'
        elif line.startswith('flat.'):
            num = int(line.split('=')[0][5:])
            if 1 <= num <= 6:
                medieval[i] = 'flat.%d=/textures/campaign/%s.bmp' % (num, {1:'medieval_ground', 2:'medieval_ceiling', 3:'medieval_wood', 5:'medieval_wood_ceiling'}.get(num, 'medieval_stone'))
    medieval.extend(lava_lines)
    (outdir/'medieval.c3m').write_text('\n'.join(medieval)+'\n')

    # Fourth episode: industrial/alien walls from the shipped texture archive.
    # Original horizontal industrial/alien surfaces, not inherited MAP.01 wood.
    future_files = ['ALI_01  .png', 'ALI_02  .png', 'ALIENG01.png', 'BTECH01 .png', '07_ALI_0.png']
    with zipfile.ZipFile(ROOT / 'tex.zip') as zf:
        for i, name in enumerate(future_files):
            with tempfile.NamedTemporaryFile(suffix='.png') as temp:
                temp.write(zf.read(name)); temp.flush()
                w,h,pixels = read_png(temp.name)
            assert w in (64, 128) and h in (64, 128)
            colors, indices = to_indexed_15(pixels)
            write_bmp4(str(outdir/('future%d.bmp' % i)),w,h,colors,indices)
    future = (outdir/'materials.c3m').read_text().splitlines()
    for i,line in enumerate(future):
        if line.startswith('wall.'):
            num = int(line.split('=')[0][5:])
            if 1 <= num <= 25:
                future[i] = 'wall.%d=/textures/campaign/future%d.bmp' % (num, num % len(future_files))
        elif line.startswith('flat.'):
            num = int(line.split('=')[0][5:])
            if 1 <= num <= 6:
                texture = {1:'future_floor', 2:'future_ceiling', 4:'future_metal', 5:'future_grate'}.get(num, 'future_floor')
                future[i] = 'flat.%d=/textures/campaign/%s.bmp' % (num, texture)
    future.extend(lava_lines)
    (outdir/'future.c3m').write_text('\n'.join(future)+'\n')


def door_corridor_runs(rows, cells, x, y, dx, dy):
    """Contiguous straight, one-cell-wide corridors adjoining a door.

    Two or more corridor cells distinguish a long hall from a doorway in
    a single wall. Platforms are excluded: their door has real stair treads.
    """
    runs = []
    for sign in (-1, 1):
        cx, cy = x + sign*dx, y + sign*dy
        run = []
        while ((cx,cy) in cells and rows[cy][cx] in '.C'
               and (cx-dy,cy+dx) not in cells and (cx+dy,cy-dx) not in cells):
            run.append((cx,cy))
            cx += sign*dx; cy += sign*dy
        runs.append(run)
    return runs


def sector_light_level(theme, kind, sky, light_x, light_y, lights):
    """Return the authored 0..15 sector exposure for a point in the level.

    Enclosed space starts dim; authored fixtures brighten only their nearby
    sectors, with a deliberately steep falloff so the gaps between fixtures
    stay atmospheric. Open sky and lava retain their own bright ambient floors.
    """
    if kind == 'L':
        light_level = 13
    elif sky:
        light_level = 13 if theme == 'future' else 14
    else:
        light_level = 5

    for lx, ly, intensity, radius in lights:
        dx = light_x - (lx + 0.5)
        dy = light_y - (ly + 0.5)
        distance = (dx * dx + dy * dy) ** 0.5
        if distance <= radius:
            candidate = intensity - int(distance * 4)
            if candidate > light_level:
                light_level = candidate

    if kind == 'L' or sky:
        return max(12, min(15, light_level))
    return max(5, min(15, light_level))


def compile_level(index, level):
    sys.path.insert(0, os.environ.get('C3D2_SCRIPTS', '/tmp/CovertOps3D-RE/scripts'))
    try:
        import c3d2_core
    except ImportError:
        # Current upstream renamed its compiler core; the local adapter emits
        # the same C3B1 records while retaining the upstream BSP/PVS builder.
        sys.path.insert(0, str(ROOT / 'tools'))
        import c3d2_compat as c3d2_core
    cells, spawn, exit_ = validate(level)
    rows = level['rows']
    # Use fine grid units so door panels and real floor treads fit exactly,
    # rather than representing each 96-unit cell as one enormous tread.
    microcells = {(x*SUBDIVISIONS+u, y*SUBDIVISIONS+v)
                  for x,y in cells for u in range(SUBDIVISIONS) for v in range(SUBDIVISIONS)}
    # A 128-unit full panel at long corridors, or a 64-unit half panel at
    # short wall openings. Widen each adjoining straight hall to match.
    extras = {}
    for x,y in cells:
        if rows[y][x] not in 'DGRY': continue
        horizontal = (x-1,y) in cells and (x+1,y) in cells
        dx,dy = (1,0) if horizontal else (0,1)
        runs = door_corridor_runs(rows, cells, x, y, dx, dy)
        wide = [x,y] not in level.get('door_steps', []) and max(map(len, runs)) >= 2
        for cross in range(-2 if wide else 0, SUBDIVISIONS+2 if wide else SUBDIVISIONS):
            for along in range(SUBDIVISIONS):
                mx = x*SUBDIVISIONS + (along if dx else cross)
                my = y*SUBDIVISIONS + (cross if dx else along)
                if not wide and (cross < 2 or cross >= 10):
                    microcells.discard((mx,my))
                elif wide and (cross < 0 or cross >= SUBDIVISIONS):
                    assert (mx//SUBDIVISIONS,my//SUBDIVISIONS) not in cells, 'wide door must cut solid jamb'
                    extras[mx,my]=(x,y)
                    microcells.add((mx,my))
        if wide:
            for run in runs:
                for cx,cy in run:
                    for cross in (-2,-1,SUBDIVISIONS,SUBDIVISIONS+1):
                        for along in range(SUBDIVISIONS):
                            mx=cx*SUBDIVISIONS+(along if dx else cross)
                            my=cy*SUBDIVISIONS+(cross if dx else along)
                            assert (mx//SUBDIVISIONS,my//SUBDIVISIONS) not in cells, 'wide corridor needs solid shoulders'
                            extras[mx,my]=(cx,cy)
                            microcells.add((mx,my))
    unassigned = set(microcells)
    stairs = {}
    for x,y in level.get('door_steps', []):
        # The high landing fixes both the axis and direction of the flight.
        high = [(dx,dy) for dx,dy in ((-1,0),(1,0),(0,-1),(0,1))
                if cells.get((x+dx,y+dy)) == PLATFORM]
        assert len(high) == 1
        stairs[x,y] = (high[0][0],high[0][1],0,True)
    for x,y,dx,dy,base in level.get('stair_flights', []):
        stairs[x,y] = (dx,dy,base,False)
    window_points = {}
    for x,y,side in level.get('facade_windows', []):
        label = (x, y, side)
        x *= SUBDIVISIONS; y *= SUBDIVISIONS
        if side in ('w', 'e'):
            xx = x + (SUBDIVISIONS if side == 'e' else 0)
            points = [(xx, y+i) for i in range(SUBDIVISIONS+1)]
        else:
            yy = y + (SUBDIVISIONS if side == 's' else 0)
            points = [(x+i, yy) for i in range(SUBDIVISIONS+1)]
        for i in range(SUBDIVISIONS):
            window_points[frozenset((points[i], points[i+1]))] = label
    fence_points, isolated = set(), set()
    for x,y,axis in level.get('fences', []):
        if axis == 'v':
            for i in range(SUBDIVISIONS):
                fence_points.add(frozenset(((x*SUBDIVISIONS,y*SUBDIVISIONS+i),
                                             (x*SUBDIVISIONS,y*SUBDIVISIONS+i+1))))
            isolated.update(((x-1,y),(x,y)))
        else:
            for i in range(SUBDIVISIONS):
                fence_points.add(frozenset(((x*SUBDIVISIONS+i,y*SUBDIVISIONS),
                                             (x*SUBDIVISIONS+i+1,y*SUBDIVISIONS))))
            isolated.update(((x,y-1),(x,y)))
    def material_region(field, x, y):
        for rx0,ry0,rx1,ry1,slot in level.get(field, []):
            if rx0 <= x <= rx1 and ry0 <= y <= ry1:
                return slot
        return None
    def zone(mx,my):
        x,y = extras.get((mx,my), (mx//SUBDIVISIONS,my//SUBDIVISIONS))
        c = rows[y][x]
        kind = c if c in 'DGRYL' else '.'
        sky = is_sky(level, x, y)
        height = cells[x,y]
        if (x,y) in stairs:
            dx,dy,base,is_door = stairs[x,y]
            offset = (mx - x*SUBDIVISIONS) if dx else (my - y*SUBDIVISIONS)
            if dx < 0 or dy < 0: offset = SUBDIVISIONS - 1 - offset
            tread = offset // 3
            # Four 24-unit treads; middle two share one 48-unit gate.
            height = base + (6,12,12,18)[tread]
            kind = kind if is_door and tread in (1,2) else '.'
            group = (x,y,'stair', 1 if tread in (1,2) else tread)
        else:
            group = (x,y) if kind in 'DGRY' or (x,y) in isolated else ('lava' if kind == 'L' else None)
            if group is None and any(level.get(field) for field in
                                      ('wall_regions','floor_regions','ceiling_regions')):
                group = ('material', material_region('wall_regions',x,y),
                         material_region('floor_regions',x,y) if not sky else None,
                         material_region('ceiling_regions',x,y) if not sky else None)
        return (height, sky, group, OUTDOOR_CEILING if sky else INDOOR_CEILING, kind)
    rects, owners = [], {}
    for x0,y0 in sorted(microcells, key=lambda p:(p[1],p[0])):
        if (x0,y0) not in unassigned:
            continue
        height, sky, group, ceiling, kind = zone(x0,y0)
        key = zone(x0,y0)
        x1 = x0 + 1
        while x1-x0 < 7*SUBDIVISIONS and (x1,y0) in unassigned and zone(x1,y0) == key:
            x1 += 1
        y1 = y0 + 1
        while y1-y0 < 7*SUBDIVISIONS and all((x,y1) in unassigned and zone(x,y1) == key for x in range(x0,x1)):
            y1 += 1
        sid = len(rects)
        for y in range(y0,y1):
            for x in range(x0,x1):
                unassigned.remove((x,y)); owners[x,y] = sid
        rects.append((x0,y0,x1,y1,sky,height,ceiling,kind))

    # A ferry is rendered as one sector entity. Its whole swept footprint must
    # therefore remain inside one lava sector. Stops are shifted 16 units
    # toward the banks; the 32-unit deck ends exactly at each bank edge.
    for x0,y0,x1,y1 in level.get('moving_platforms', []):
        dx=(x1>x0)-(x1<x0); dy=(y1>y0)-(y1<y0)
        length=(abs(x1-x0)+abs(y1-y0))*SUBDIVISIONS
        sx=x0*SUBDIVISIONS+SUBDIVISIONS//2
        sy=y0*SUBDIVISIONS+SUBDIVISIONS//2
        ex,ey=sx+dx*length,sy+dy*length
        hx,hy=(6,4) if dx else (4,6)
        swept = {owners.get((x,y))
                 for x in range(min(sx,ex)-hx,max(sx,ex)+hx)
                 for y in range(min(sy,ey)-hy,max(sy,ey)+hy)}
        assert len(swept)==1 and None not in swept, 'ferry footprint must stay in one lava sector'
        assert rects[next(iter(swept))][7]=='L', 'ferry sector is not lava'

    verts, vmap, surfaces, walls = [], {}, [], []
    def vertex(x,y):
        p = (x * MICRO - 7 * SCALE, y * MICRO - 7 * SCALE)
        if p not in vmap:
            vmap[p] = len(verts); verts.append(p)
        return vmap[p]
    def surface(sid, tex, offset):
        surfaces.append(dict(ox=offset,oy=0,upper=tex,lower=tex,main=tex,sector=sid))
        return len(surfaces)-1
    def edge(sid, points, neighbours):
        i = 0
        while i < len(neighbours):
            nb = neighbours[i]; j = i+1
            masked = frozenset((points[i], points[i+1])) in fence_points
            window = window_points.get(frozenset((points[i], points[i+1])))
            while j < len(neighbours) and neighbours[j] == nb and (frozenset((points[j], points[j+1])) in fence_points) == masked and window_points.get(frozenset((points[j], points[j+1]))) == window:
                j += 1
            if window is not None:
                assert nb < 0 and j-i == SUBDIVISIONS, 'window panel split across sectors'
            if nb < 0 or sid < nb:
                door = rects[sid][7] in 'DGRY' or (nb >= 0 and rects[nb][7] in 'DGRY')
                # Material follows the era and setting, not the arbitrary BSP
                # sector number (which used to alternate unrelated wall art).
                theme = level.get('theme')
                if window: tex = 23
                elif masked: tex = 46
                elif door: tex = 47
                elif theme == 'egypt': tex = 1 if rects[sid][4] else 4
                elif theme == 'medieval': tex = 1 if index == 9 and rects[sid][4] else 2
                elif theme == 'future': tex = 5
                else: tex = 1 if rects[sid][4] else 10
                if not window and not masked and not door:
                    x, y = (n//SUBDIVISIONS for n in rects[sid][:2])
                    for x0, y0, x1, y1, region_tex in level.get('wall_regions', []):
                        if x0 <= x <= x1 and y0 <= y <= y1:
                            tex = region_tex
                            break
                # Continue the same U phase across split, collinear walls.
                # Special doors/fences keep their own local alignment.
                p0,p1 = points[i],points[j]
                if window or masked: offset = 0
                elif door and nb >= 0:
                    # Align pieces of the same 64/128-wide panel, including
                    # split portal segments and either viewing direction.
                    ds = sid if rects[sid][7] in 'DGRY' else nb
                    r = rects[ds]
                    if p0[0] != p1[0]:
                        offset = (p0[0]-r[0] if p1[0]>p0[0] else r[2]-p0[0])*MICRO
                    else:
                        offset = (p0[1]-r[1] if p1[1]>p0[1] else r[3]-p0[1])*MICRO
                elif door: offset = 0
                elif p0[0] != p1[0]: offset = ((p0[0]*MICRO - 7*SCALE) * (1 if p1[0] > p0[0] else -1)) % 128
                else: offset = ((p0[1]*MICRO - 7*SCALE) * (1 if p1[1] > p0[1] else -1)) % 128
                back_offset = offset
                if door and nb >= 0:
                    # Back BSP segments traverse the wall in reverse, with
                    # their own split offsets measured from the opposite end.
                    panel_length = ((r[2]-r[0]) if p0[0] != p1[0] else (r[3]-r[1]))*MICRO
                    wall_length = (abs(p1[0]-p0[0])+abs(p1[1]-p0[1]))*MICRO
                    back_offset = panel_length - wall_length - offset
                a = surface(sid,tex,offset)
                b = surface(nb,tex,back_offset) if nb >= 0 else -1
                walls.append(dict(sv=vertex(*points[i]), ev=vertex(*points[j]),
                                  flags=(12 if door else 4) if nb >= 0 else 1, type=50 if masked else 0, special=0, front=a, back=b))
            i = j
    for sid,(x0,y0,x1,y1,sky,height,ceiling,kind) in enumerate(rects):
        edge(sid, [(x0,y) for y in range(y0,y1+1)], [owners.get((x0-1,y),-1) for y in range(y0,y1)])
        edge(sid, [(x,y1) for x in range(x0,x1+1)], [owners.get((x,y1),-1) for x in range(x0,x1)])
        edge(sid, [(x1,y) for y in range(y1,y0-1,-1)], [owners.get((x1,y-1),-1) for y in range(y1,y0,-1)])
        edge(sid, [(x,y0) for x in range(x1,x0-1,-1)], [owners.get((x-1,y0-1),-1) for x in range(x1,x0,-1)])
    sectors = []
    door_types = {'D': 100, 'G': 101, 'R': 102, 'Y': 103}
    for i,(x0,y0,x1,y1,sky,h,ceiling,kind) in enumerate(rects):
        theme = level.get('theme')
        if kind == 'L':
            floor_tex = 39
        elif theme == 'egypt':
            floor_tex = 1 if sky else 3
        elif theme == 'medieval':
            # The inn and library have wood floors; outdoor streets are cobbled.
            region = next((t for ax,ay,bx,by,t in level.get('wall_regions', [])
                           if ax <= x0//SUBDIVISIONS <= bx and ay <= y0//SUBDIVISIONS <= by), None)
            floor_tex = 3 if region in (20,21) else 1 if sky else 4
        elif theme == 'future':
            floor_tex = (1,4,5)[(i+index) % 3]
        else:
            # MAP.01's slot 1 is a dark industrial tread and slot 2 is
            # rough paved ground. Never assign its wood (4) or sand (5) to
            # industrial rooms or courtyards based on arbitrary sector IDs.
            floor_tex = 2 if sky else 1
        if not sky and kind != 'L':
            for rx0,ry0,rx1,ry1,slot in level.get('floor_regions', []):
                if rx0 <= x0//SUBDIVISIONS <= rx1 and ry0 <= y0//SUBDIVISIONS <= ry1:
                    floor_tex = slot
                    break
        # All treads in a flight share the same material/light, so the visible
        # bands are actual changes in height, not unrelated texture patches.
        macro = ((x0+x1)//(2*SUBDIVISIONS), (y0+y1)//(2*SUBDIVISIONS)) if kind in door_types else (x0//SUBDIVISIONS, y0//SUBDIVISIONS)
        if macro in stairs and theme == 'future':
            choices = (1,4,5)
            floor_tex = choices[(macro[0]+macro[1]+index) % len(choices)]
        # Stair treads share the light of their macro cell; other sectors use
        # their own centre so fixtures produce localized pools of light.
        if macro in stairs:
            light_cx, light_cy = macro[0] + 0.5, macro[1] + 0.5
        else:
            light_cx = ((x0 + x1) / 2) / SUBDIVISIONS
            light_cy = ((y0 + y1) / 2) / SUBDIVISIONS
        light_level = sector_light_level(
            theme, kind, sky, light_cx, light_cy, level.get('lights', []))
        light = light_level << 4
        ceiling_tex = 51 if sky else 5 if theme == 'medieval' and region in (20,21) else 2
        if not sky:
            cell_x, cell_y = x0//SUBDIVISIONS, y0//SUBDIVISIONS
            for rx0,ry0,rx1,ry1,slot in level.get('ceiling_regions', []):
                if rx0 <= cell_x <= rx1 and ry0 <= cell_y <= ry1:
                    ceiling_tex = slot
                    break
        sectors.append(dict(floor=h, ceil=ceiling, ceil_tex=ceiling_tex,
                            floor_tex=floor_tex,
                            light_packed=light,
                            tag=(macro[0] << 8) | macro[1] if kind in door_types else 0,
                            type=104 if kind == 'L' else door_types.get(kind, 0)))
    def center(cell):
        x,y=cell
        return ((x-7)*SCALE + SCALE//2, (y-7)*SCALE + SCALE//2)
    px,pz = center(spawn); ex,ez = center(exit_)
    lvl = c3d2_core.LEGACY.Level()
    lvl.vertices, lvl.walls, lvl.surfaces, lvl.sectors = verts, walls, surfaces, sectors
    lvl.objects = [dict(x=px,z=pz,angle=2048,type=1,param=0)]
    report = c3d2_core.LEGACY.rebuild_derived(lvl, validate=True)
    if report.fail_samples:
        raise RuntimeError('BSP validation failed: %r' % report.fail_samples[:3])
    solids = []
    for w in walls:
        if w['back'] < 0:
            ax,ay = verts[w['sv']]; bx,by = verts[w['ev']]
            solids.append((ax//MICRO+7*SUBDIVISIONS,ay//MICRO+7*SUBDIVISIONS,bx//MICRO+7*SUBDIVISIONS,by//MICRO+7*SUBDIVISIONS))
    lvl.pvs = build_pvs(rects, solids, margin=2*SUBDIVISIONS)
    # Later eras have their own palette rather than reusing the base textures.
    materials = {'egypt': 'egypt.c3m', 'medieval': 'medieval.c3m', 'future': 'future.c3m'}.get(level.get('theme'), 'materials.c3m')
    path = ROOT / ('res/levels/level%d.c3b' % index)
    c3d2_core.dump_c3b(lvl, '/textures/campaign/' + materials, str(path), None)
    write_entities(index, level)
    write_roofs(index, level)
    (ROOT / ('res/levels/platforms%d.bin' % index)).write_bytes(encode_platforms(level))
    print('level %d: %s, %d cells, %d sectors, %d walls; jump required' %
          (index,level['name'],len(cells),len(rects),len(walls)))


def encode_entities(level):
    """Compile entity placement without rebuilding unchanged C3B geometry."""
    _, spawn, exit_ = validate(level)
    def center(cell):
        return ((cell[0] - 7) * SCALE + SCALE // 2, (cell[1] - 7) * SCALE + SCALE // 2)
    px,pz = center(spawn); ex,ez = center(exit_)
    data = bytearray(struct.pack('>hhhhh',px,pz,2048,ex,ez))
    data += struct.pack('>H',len(level['monsters']))
    for kind,x,y in level['monsters']:
        a,b = center((x,y)); data += struct.pack('>BhhB',kind,a,b,0)
    data += struct.pack('>H',len(level['items']))
    for kind,x,y in level['items']:
        a,b = center((x,y)); data += struct.pack('>Bhh',kind,a,b)
    props = level.get('props', [])
    data += struct.pack('>H',len(props))
    for prop in props:
        kind,x,y,ox,oz = prop[:5]
        angle = prop[5] if len(prop) == 6 else (6 if kind == 38 else 2 if kind in (39,40) else 0)
        a,b = center((x,y))
        half = 17 if kind == 30 else 20 if kind == 40 else 14 if kind in (31,32,36,45) else 9 if kind == 44 else 7 if kind == 46 else 0  # machinery is non-solid
        data += struct.pack('>BhhBhh',kind,a+ox,b+oz,angle,half,half)
    return bytes(data)


def encode_platforms(level):
    tracks = level.get('moving_platforms', [])
    data = bytearray(struct.pack('>B', len(tracks)))
    for x0,y0,x1,y1 in tracks:
        dx=(x1>x0)-(x1<x0); dy=(y1>y0)-(y1<y0)
        data += struct.pack('>hhhh', (x0-7)*SCALE+SCALE//2-16*dx, (y0-7)*SCALE+SCALE//2-16*dy,
                            (x1-7)*SCALE+SCALE//2+16*dx, (y1-7)*SCALE+SCALE//2+16*dy)
    return bytes(data)


def encode_roofs(level):
    roofs = level.get('roofs', [])
    data = bytearray(struct.pack('>B', len(roofs)))
    for x0,y0,x1,y1,eave,rise in roofs:
        data += struct.pack('>hhhhhh', (x0-7)*SCALE, (y0-7)*SCALE,
                            (x1-7)*SCALE, (y1-7)*SCALE, eave, rise)
    return bytes(data)


def write_roofs(index, level):
    (ROOT / ('res/levels/roofs%d.bin' % index)).write_bytes(encode_roofs(level))


def write_entities(index, level):
    (ROOT / ('res/levels/entities%d.bin' % index)).write_bytes(encode_entities(level))


def build_all_levels():
    build_materials()
    for index, level in enumerate(load_maps(), 1):
        compile_level(index, level)


if __name__ == '__main__':
    if sys.argv[1:] == ['--entities-only']:
        for index, level in enumerate(load_maps(), 1):
            validate(level)
            write_entities(index, level)
            write_roofs(index, level)
            (ROOT / ('res/levels/platforms%d.bin' % index)).write_bytes(encode_platforms(level))
        print('Built entity, roof and platform sidecars for all campaign levels')
    elif len(sys.argv) == 1:
        build_all_levels()
    else:
        raise SystemExit('Usage: build_campaign.py [--entities-only]')
