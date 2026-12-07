#!/usr/bin/env python3
"""Validate authored grids and write an actual key-aware route for the Java harness."""
from collections import deque
from pathlib import Path
import sys
root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root/'tools'))
from build_campaign import load_maps, validate, encode_entities, encode_roofs
levels = load_maps()
for index, level in enumerate(levels, 1):
    assert encode_entities(level) == (root / ('res/levels/entities%d.bin' % index)).read_bytes(), ('stale entity sidecar', index)
    assert encode_roofs(level) == (root / ('res/levels/roofs%d.bin' % index)).read_bytes(), ('stale roof sidecar', index)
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
row = broken['rows'][11]; broken['rows'][11] = row[:17] + 'O' + row[18:]
try:
    validate(broken)
except AssertionError as exc:
    assert 'door missing supporting jambs' in str(exc)
else:
    raise AssertionError('unsupported gate accepted')
# Every authored roof rises at most half the 128-unit wall height.
for index, count in ((8,3), (9,3)):
    assert len(levels[index]['roofs']) == count
    assert all(r[-1] == 64 for r in levels[index]['roofs'])
broken = dict(levels[8]); broken['roofs'] = [[1,6,8,11,12,65]]
try: validate(broken)
except AssertionError: pass
else: raise AssertionError('roof taller than half a wall accepted')
# A roof must have enough room for two 45-degree slopes and their corner hips.
broken = dict(levels[8]); broken['roofs'] = [[2,7,3,8,12,64]]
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
for window in ([10,10,'w'], [3,10,'w'], [8,14,'w'], [8,10,'z']):
    broken = dict(levels[8]); broken['facade_windows'] = [window]
    try: validate(broken)
    except AssertionError: pass
    else: raise AssertionError('invalid facade window accepted: %r' % (window,))
broken = dict(levels[8]); broken['facade_windows'] = [[8,10,'w'],[8,10,'w']]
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
# Palms are restricted to Egyptian sky cells; roofed temples stay untouched.
assert len([p for p in levels[4]['props'] if p[0] == 46]) == 4
for index in (5,6,7): assert not any(p[0] == 46 for p in levels[index].get('props', []))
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
# The generated manifests must not use any actively assigned wall texture as a
# horizontal surface; also protect the deliberately chosen era-specific flats.
for name, slots in (('materials', (1,2,4,5)), ('egypt', (1,2,3)), ('medieval', (1,2,3,4,5)), ('future', (1,2,4,5))):
    manifest = {}
    for line in (root/'res/textures/custom/campaign'/ (name + '.c3m')).read_text().splitlines():
        if '=' in line:
            k,v = line.split('=',1); manifest[k] = v
    walls = {manifest['wall.%d' % n] for n in range(1,26)}
    floors = {manifest['flat.%d' % n] for n in slots}
    assert not walls & floors, (name, 'wall texture assigned to flat', walls & floors)
    for path in floors: assert (root/'res'/path.lstrip('/')).is_file(), path
    # Catch duplicated wall art even if copied under a new filename.
    wall_data = {(root/'res'/p.lstrip('/')).read_bytes() for p in walls}
    assert not any((root/'res'/p.lstrip('/')).read_bytes() in wall_data for p in floors), (name, 'wall art copied to flat')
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
        def route_to(initial, dest):
            parents, q = {initial:None}, deque([initial])
            found = None
            while q:
                state = q.popleft(); (x,y),mask = state
                if (x,y) == dest: found=state; break
                for p in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                    # The scripted route must not require intentional lava damage.
                    if p not in cells or rows[p[1]][p[0]] == 'L' or abs(cells[p]-cells[x,y])>24 or frozenset(((x,y),p)) in fences: continue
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
