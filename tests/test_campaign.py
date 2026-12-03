#!/usr/bin/env python3
"""Validate authored grids and write an actual key-aware route for the Java harness."""
from collections import deque
from pathlib import Path
import sys
root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root/'tools'))
from build_campaign import load_maps, validate
levels = load_maps()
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
