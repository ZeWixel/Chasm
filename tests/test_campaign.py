#!/usr/bin/env python3
"""Check authored map invariants and generate routes for the runtime test."""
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
        parent, q = {start: None}, deque([start])
        while q and goal not in parent:
            x,y = q.popleft()
            for p in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                if p in cells and p not in parent and abs(cells[p]-cells[x,y]) <= 24:
                    parent[p] = (x,y); q.append(p)
        route = []
        p = goal
        while p is not None:
            route.append(p); p = parent[p]
        route.reverse()
        out.write(str(len(cells))+'\n')
        for (x,y),height in sorted(cells.items()): out.write('%d %d %d\n' % (x,y,height))
        out.write(str(len(route))+'\n')
        for x,y in route: out.write('%d %d %d\n' % (x,y,cells[x,y]))
        print('%s: %d cells, %d-cell route, jump required' % (level['name'],len(cells),len(route)))
