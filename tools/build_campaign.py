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
from collections import deque

ROOT = Path(__file__).resolve().parents[1]
from pvs import build_pvs

SCALE = 96
PLATFORM = 24


def load_maps():
    return json.loads((ROOT / 'tools/campaign/levels.json').read_text())


def validate(level):
    rows = level['rows']
    assert rows and all(len(row) == len(rows[0]) for row in rows)
    assert all(c in '#.PSE' for row in rows for c in row)
    cells = {(x, y): (PLATFORM if c == 'P' else 0)
             for y, row in enumerate(rows) for x, c in enumerate(row) if c != '#'}
    assert 0 < len(cells) <= 256
    for marker in 'SE':
        assert sum(row.count(marker) for row in rows) == 1
    spawn = next((x,y) for y,row in enumerate(rows) for x,c in enumerate(row) if c == 'S')
    exit_ = next((x,y) for y,row in enumerate(rows) for x,c in enumerate(row) if c == 'E')
    for entries, allowed in ((level['monsters'], range(11)), (level['items'], range(17,27))):
        assert len(entries) <= 48
        for kind,x,y in entries:
            assert kind in allowed and (x,y) in cells and (x,y) not in (spawn, exit_)
    assert len(level['monsters']) <= 24
    def reach(step):
        seen, q = {spawn}, deque([spawn])
        while q:
            x,y = q.popleft()
            for p in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                if p in cells and p not in seen and abs(cells[p] - cells[x,y]) <= step:
                    seen.add(p); q.append(p)
        return seen
    assert len(reach(PLATFORM)) == len(cells), 'unreachable cell'
    assert exit_ not in reach(16), 'exit can be reached without a jump'
    return cells, spawn, exit_


def compile_level(index, level):
    sys.path.insert(0, os.environ.get('C3D2_SCRIPTS', '/tmp/CovertOps3D-RE/scripts'))
    import c3d2_core
    cells, spawn, exit_ = validate(level)
    unassigned = set(cells)
    rects, owners = [], {}
    for x0,y0 in sorted(cells, key=lambda p:(p[1],p[0])):
        if (x0,y0) not in unassigned:
            continue
        height = cells[x0,y0]
        x1 = x0 + 1
        while x1-x0 < 7 and (x1,y0) in unassigned and cells[x1,y0] == height:
            x1 += 1
        y1 = y0 + 1
        while y1-y0 < 7 and all((x,y1) in unassigned and cells[x,y1] == height for x in range(x0,x1)):
            y1 += 1
        sid = len(rects)
        for y in range(y0,y1):
            for x in range(x0,x1):
                unassigned.remove((x,y)); owners[x,y] = sid
        rects.append((x0,y0,x1,y1,False,height))

    verts, vmap, surfaces, walls = [], {}, [], []
    def vertex(x,y):
        p = ((x - 7) * SCALE, (y - 7) * SCALE)
        if p not in vmap:
            vmap[p] = len(verts); verts.append(p)
        return vmap[p]
    def surface(sid, tex):
        surfaces.append(dict(ox=0,oy=0,upper=tex,lower=tex,main=tex,sector=sid))
        return len(surfaces)-1
    def edge(sid, points, neighbours):
        i = 0
        while i < len(neighbours):
            nb = neighbours[i]; j = i+1
            while j < len(neighbours) and neighbours[j] == nb:
                j += 1
            if nb < 0 or sid < nb:
                tex = 1 + (sid * 7 + index * 5) % 25
                a = surface(sid,tex)
                b = surface(nb,tex) if nb >= 0 else -1
                walls.append(dict(sv=vertex(*points[i]), ev=vertex(*points[j]),
                                  flags=4 if nb >= 0 else 1, type=0, special=0, front=a, back=b))
            i = j
    for sid,(x0,y0,x1,y1,sky,height) in enumerate(rects):
        edge(sid, [(x0,y) for y in range(y0,y1+1)], [owners.get((x0-1,y),-1) for y in range(y0,y1)])
        edge(sid, [(x,y1) for x in range(x0,x1+1)], [owners.get((x,y1),-1) for x in range(x0,x1)])
        edge(sid, [(x1,y) for y in range(y1,y0-1,-1)], [owners.get((x1,y-1),-1) for y in range(y1,y0,-1)])
        edge(sid, [(x,y0) for x in range(x1,x0-1,-1)], [owners.get((x-1,y0-1),-1) for x in range(x1,x0,-1)])
    sectors = [dict(floor=h, ceil=128, ceil_tex=2, floor_tex=1 + ((i+index) % 6),
                    light_packed=(12 + (i%3)) << 4, tag=0, type=0)
               for i,(*_,h) in enumerate(rects)]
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
            solids.append((ax//SCALE+7,ay//SCALE+7,bx//SCALE+7,by//SCALE+7))
    lvl.pvs = build_pvs(rects, solids)
    # Industrial textures from the already shipped MAP.01 material palette.
    path = ROOT / ('res/levels/level%d.c3b' % index)
    c3d2_core.dump_c3b(lvl, '/textures/custom/L1/materials.c3m', str(path), None)
    data = bytearray(struct.pack('>hhhhh',px,pz,2048,ex,ez))
    data += struct.pack('>H',len(level['monsters']))
    for kind,x,y in level['monsters']:
        a,b = center((x,y)); data += struct.pack('>BhhB',kind,a,b,0)
    data += struct.pack('>H',len(level['items']))
    for kind,x,y in level['items']:
        a,b = center((x,y)); data += struct.pack('>Bhh',kind,a,b)
    data += struct.pack('>H',0)  # no solid props obstructing authored routes
    (ROOT / ('res/levels/entities%d.bin' % index)).write_bytes(data)
    print('level %d: %s, %d cells, %d sectors, %d walls; jump required' %
          (index,level['name'],len(cells),len(rects),len(walls)))


def build_all_levels():
    for index, level in enumerate(load_maps(), 1):
        compile_level(index, level)


if __name__ == '__main__':
    build_all_levels()
