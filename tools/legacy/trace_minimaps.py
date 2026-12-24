#!/usr/bin/env python3
"""Trace the supplied 16 original Chasm automap PNGs into coarse grid plans.

The automap PNGs show open floor fills in RGB(68,70,65), wall lines in
RGB(237,231,207), exterior in RGB(18,22,25), and the player marker in orange.
This converter samples the original floor fill on a variable square grid,
keeps only the component connected to the player start, and chooses the farthest
reachable tile as a temporary exit marker. The maps are reduced to the J2ME campaign's 256-walkable-cell budget. At that
scale the trace is an approximate room-and-corridor plan, not a pixel-accurate
reconstruction. The images contain no reliable key, door-color, enemy, height,
or exit annotations; those gameplay details must be authored separately.
"""
from collections import deque
import argparse
import json
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
SOURCE_DIR = ROOT / "original-minimaps"
OUTPUT = ROOT / "tools/legacy/traced_minimaps.json"
sys.path.insert(0, str(ROOT / "tools"))
from png_to_bmp4 import read_png

FLOOR = (68, 70, 65)
START_COLOR = lambda p: p[0] > 240 and p[1] < 130 and p[2] < 70
TARGET = 240
MIN_CELLS, MAX_CELLS = 180, 256


def regions(path):
    width, height, pixels = read_png(str(path))
    floor = []
    starts = []
    for i, pixel in enumerate(pixels):
        rgb = pixel[:3]
        if rgb == FLOOR:
            floor.append((i % width, i // width))
        elif START_COLOR(rgb):
            starts.append((i % width, i // width))
    if not floor or not starts:
        raise ValueError(f"{path.name}: missing floor fill or orange player marker")
    x0 = min(x for x, _ in floor); x1 = max(x for x, _ in floor)
    y0 = min(y for _, y in floor); y1 = max(y for _, y in floor)
    return width, height, pixels, floor, starts, (x0, y0, x1, y1)


def raster_candidate(pixels, width, starts, bounds, scale):
    x0, y0, x1, y1 = bounds
    crop_w, crop_h = x1 - x0 + 1, y1 - y0 + 1
    gw = max(4, int(round(crop_w / scale)))
    gh = max(4, int(round(crop_h / scale)))
    # Sampling a tiny patch at each tile centre preserves the thin wall lines
    # that encode rooms and corridor bends. Area averaging instead washes
    # those walls away and makes large maps look like open rectangles.
    radius = max(2, int(round(min(crop_w / gw, crop_h / gh) * 0.30)))
    offsets = (-radius, 0, radius)
    occupied = set()
    scores = {}
    for gy in range(gh):
        cy = int(round(y0 + (gy + 0.5) * crop_h / gh))
        for gx in range(gw):
            cx = int(round(x0 + (gx + 0.5) * crop_w / gw))
            count = 0
            for dy in offsets:
                yy = cy + dy
                if yy < 0 or yy >= len(pixels) // width:
                    continue
                for dx in offsets:
                    xx = cx + dx
                    if 0 <= xx < width and pixels[yy * width + xx][:3] == FLOOR:
                        count += 1
            scores[gx, gy] = count
            if count >= 5:
                occupied.add((gx, gy))

    sx_px = sum(x for x, _ in starts) / len(starts)
    sy_px = sum(y for _, y in starts) / len(starts)
    sx = int(round((sx_px - x0) * gw / crop_w))
    sy = int(round((sy_px - y0) * gh / crop_h))
    sx = min(gw - 1, max(0, sx)); sy = min(gh - 1, max(0, sy))
    if (sx, sy) not in occupied:
        if not occupied:
            raise ValueError("empty traced floor")
        sx, sy = min(occupied, key=lambda p: ((p[0] - sx) ** 2 + (p[1] - sy) ** 2,
                                               p[1], p[0]))

    # Diagonal run segments in the minimap become one-cell stair-step joins
    # on the Manhattan grid. A straight 4-neighbour flood would sever these
    # original paths at every rasterized diagonal corner.
    component = {(sx, sy)}
    queue = deque([(sx, sy)])
    while queue:
        x, y = queue.popleft()
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1),
                       (-1, -1), (-1, 1), (1, -1), (1, 1)):
            p = (x + dx, y + dy)
            if p not in occupied or p in component:
                continue
            component.add(p)
            if dx and dy:
                a, b = (x + dx, y), (x, y + dy)
                bridge = max((a, b), key=lambda q: (scores.get(q, 0), -q[1], -q[0]))
                component.add(bridge)
            queue.append(p)

    distances = {(sx, sy): 0}
    parents = {}
    queue = deque([(sx, sy)])
    while queue:
        x, y = queue.popleft()
        for p in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if p in component and p not in distances:
                distances[p] = distances[(x, y)] + 1
                parents[p] = (x, y)
                queue.append(p)
    exit_cell = max(distances, key=lambda p: (distances[p], p[1], p[0]))
    path = []
    p = exit_cell
    while True:
        path.append(p)
        if p == (sx, sy):
            break
        p = parents[p]
    path.reverse()

    rows = []
    for y in range(gh):
        rows.append(''.join('S' if (x, y) == (sx, sy) else
                            'E' if (x, y) == exit_cell else
                            '.' if (x, y) in component else '#'
                            for x in range(gw)))
    return {
        "rows": rows,
        "start": [sx, sy],
        "exit": list(exit_cell),
        "path": [list(p) for p in path],
        "reachable_cells": len(component),
        "discarded_components_cells": len(occupied - component),
        "grid": [gw, gh],
        "scale_px": scale,
    }


def trace(path):
    width, height, pixels, floor, starts, bounds = regions(path)
    initial = math.sqrt(len(floor) / TARGET)
    # Search a deterministic fine scale range so the best approximation can
    # fit beneath the J2ME 256-cell ceiling without a coarse jump in topology.
    low, high = initial * 0.8, initial * 1.2
    scales = [round(max(12, low + step), 1)
              for step in range(int(math.ceil(high - low)) + 1)
              if low + step <= high]
    candidates = [raster_candidate(pixels, width, starts, bounds, s) for s in scales]
    viable = [c for c in candidates if MIN_CELLS <= c["reachable_cells"] <= MAX_CELLS]
    if viable:
        chosen = min(viable, key=lambda c: (abs(c["reachable_cells"] - TARGET),
                                            c["discarded_components_cells"],
                                            c["grid"][0] * c["grid"][1]))
    else:
        chosen = min(candidates, key=lambda c: (max(0, MIN_CELLS - c["reachable_cells"],
                                                        c["reachable_cells"] - MAX_CELLS),
                                                abs(c["reachable_cells"] - TARGET),
                                                c["discarded_components_cells"]))
    chosen["source_size"] = [width, height]
    chosen["source_bounds"] = list(bounds)
    return chosen


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--levels", nargs="+", type=int, default=[3],
                        help="minimap numbers to retrace (default: 3)")
    args = parser.parse_args()
    result = json.loads(OUTPUT.read_text()) if OUTPUT.exists() else {}
    for index in args.levels:
        if not 1 <= index <= 16:
            parser.error("level numbers must be from 1 to 16")
        source = SOURCE_DIR / f"{index:02}.png"
        plan = trace(source)
        if plan["reachable_cells"] > 256:
            raise ValueError(f"M{index:02}: trace exceeded the 256-cell J2ME limit")
        result[str(index)] = plan
        print("%02d: %dx%d, %d cells, %d off-component, scale %.1f, %d-step S-E" %
              (index, plan["grid"][0], plan["grid"][1], plan["reachable_cells"],
               plan["discarded_components_cells"], plan["scale_px"], len(plan["path"]) - 1))
    OUTPUT.write_text(json.dumps(result, indent=2) + "\n")
    print(f"wrote {OUTPUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
