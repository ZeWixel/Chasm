#!/usr/bin/env python3
"""Check shipped geometry and texture phases, including reversed BSP splits."""
from collections import defaultdict
from pathlib import Path
import struct
import sys

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / 'tools'))
from build_campaign import load_maps, validate, door_corridor_runs, SCALE


def read_level(path):
    data = path.read_bytes()
    magic, version, flags, _, nv, nw, no, ns, nsec, nn, nl, nseg = struct.unpack_from('<4sBBh8H', data)
    assert magic == b'C3B1' and version == 1
    off = struct.calcsize('<4sBBh8H')
    n, = struct.unpack_from('<H', data, off); off += 2 + n
    if flags & 1:
        n, = struct.unpack_from('<H', data, off); off += 2 + n
    def section(fmt, count):
        nonlocal off
        size = struct.calcsize(fmt)
        result = [struct.unpack_from(fmt, data, off+i*size) for i in range(count)]
        off += size*count
        return result
    vertices = section('<hh', nv)
    walls = section('<HHhhBBBB', nw)
    section('<hhhhh', no)
    surfaces = section('<hhBBBBH', ns)
    sectors = section('<hhBBBBhh', nsec)
    section('<hhhhhh', nn)
    section('<HHH', nl)
    segments = section('<HHHBh', nseg)
    return vertices, walls, surfaces, sectors, segments

for name, expected_width, expected_height in (('door.bmp', 64, 128), ('medieval6.bmp', 128, 128)):
    data = (root / 'res/textures/campaign' / name).read_bytes()
    width, height = struct.unpack_from('<ii', data, 18)
    assert (width, height) == (expected_width, expected_height), (name, width, height)

counts = [0, 0]
for number, level in enumerate(load_maps(), 1):
    cells, _, _ = validate(level)
    rows = level['rows']
    vertices, walls, surfaces, sectors, segments = read_level(root / ('res/levels/level%d.c3b' % number))
    expected = {}
    for x,y in cells:
        if rows[y][x] not in 'DGRY': continue
        dx,dy = (1,0) if (x-1,y) in cells and (x+1,y) in cells else (0,1)
        runs = door_corridor_runs(rows, cells, x, y, dx, dy)
        wide = [x,y] not in level.get('door_steps', []) and max(map(len, runs)) >= 2
        expected[(x<<8)|y] = (x,y,dx,dy,128 if wide else 64)
        counts[wide] += 1
    door_sectors = {i:s for i,s in enumerate(sectors) if 100 <= s[-1] <= 103}
    assert len(door_sectors) == len(expected), (number, 'door count')
    assert {s[-2] for s in door_sectors.values()} == set(expected), (number, 'door tags')
    covered = defaultdict(list)
    for sv,ev,di,facing,split_offset in segments:
        wall = walls[di]
        if wall[3] < 0: continue
        sides = (surfaces[wall[2]], surfaces[wall[3]])
        doors = [s[-1] for s in sides if s[-1] in door_sectors]
        if len(doors) != 1: continue
        sid = doors[0]
        x,y,dx,dy,width = expected[door_sectors[sid][-2]]
        a,b = vertices[sv],vertices[ev]
        # Only the two door faces across the passage, not its side jambs.
        if (dx and a[0] != b[0]) or (dy and a[1] != b[1]): continue
        axis = 1 if dx else 0
        centre = ((y if dx else x)-7)*SCALE + SCALE//2
        low,high = centre-width//2, centre+width//2
        assert low <= a[axis] <= high and low <= b[axis] <= high, (number, x,y,a,b)
        sign = 1 if b[axis] > a[axis] else -1
        phase = a[axis]-low if sign > 0 else high-a[axis]
        surface = sides[facing]
        assert surface[4] == 47, (number,x,y,'door texture')
        assert surface[0] + split_offset == phase, (number,x,y,a,b,facing,surface[0],split_offset,phase)
        fixed = a[0] if dx else a[1]
        covered[(sid,fixed,facing)].append((min(a[axis],b[axis]),max(a[axis],b[axis])))
    for sid,s in door_sectors.items():
        x,y,dx,dy,width = expected[s[-2]]
        axis = x if dx else y
        start = (axis-7)*SCALE
        depth = 48 if [x,y] in level.get('door_steps', []) else 96
        ends = (start+24, start+72) if depth == 48 else (start,start+96)
        low = ((y if dx else x)-7)*SCALE+48-width//2
        for side in ends:
            for facing in (0,1):
                spans = sorted(covered[(sid,side,facing)])
                pos = low
                for a,b in spans:
                    assert a == pos, (number,x,y,side,facing,'gap/overlap',spans)
                    pos = b
                assert pos == low+width, (number,x,y,side,facing,'incomplete face',spans)
print('Door panels: %d half-width and %d full-width, both faces and BSP UV splits OK' % tuple(counts))
