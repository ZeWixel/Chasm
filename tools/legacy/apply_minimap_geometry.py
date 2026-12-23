#!/usr/bin/env python3
"""Apply traced source automaps to hand-authored campaign grids.

This conversion deliberately treats automaps as geometry references only.
It preserves mission names, enemy/object types, access-key progression, and
level-specific gameplay metadata while moving placed entities onto the traced
walkable graph. No source map contains enough data to infer item/enemy markers
or floor heights, so those remain authored rather than claimed as original.
"""
from collections import deque
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CAMPAIGN_PATH = ROOT / "tools/campaign/levels.json"
TRACE_PATH = ROOT / "tools/legacy/traced_minimaps.json"
LOCK_FOR_KEY = {28: "G", 27: "R", 29: "Y"}
KEY_FOR_LOCK = {v: k for k, v in LOCK_FOR_KEY.items()}


def graph(rows, start):
    cells = {(x, y) for y, row in enumerate(rows) for x, c in enumerate(row) if c != "#"}
    parents = {start: None}
    queue = deque([start])
    while queue:
        x, y = queue.popleft()
        for p in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if p in cells and p not in parents:
                parents[p] = (x, y)
                queue.append(p)
    return cells, parents


def shortest_path(parents, goal):
    path = []
    cell = goal
    while cell is not None:
        path.append(cell)
        cell = parents[cell]
    return path[::-1]


def door_candidates(path, cells):
    candidates = []
    for i, (x, y) in enumerate(path):
        horizontal = ((x - 1, y) in cells and (x + 1, y) in cells and
                      (x, y - 1) not in cells and (x, y + 1) not in cells)
        vertical = ((x, y - 1) in cells and (x, y + 1) in cells and
                    (x - 1, y) not in cells and (x + 1, y) not in cells)
        if horizontal or vertical:
            candidates.append((i, (x, y)))
    return candidates


def choose_nearest_path(path, index, reserved):
    for distance in range(len(path)):
        options = []
        for i in (index - distance, index + distance):
            if 0 <= i < len(path) and path[i] not in reserved:
                options.append((abs(i - index), i, path[i]))
        if options:
            return min(options)[2]
    raise ValueError("no free route cell for entity")


def choose_nearest_cell(cells, target, reserved):
    options = [p for p in cells if p not in reserved]
    if not options:
        raise ValueError("no free walkable cell for entity")
    x, y = target
    return min(options, key=lambda p: ((p[0] - x) ** 2 + (p[1] - y) ** 2,
                                       p[1], p[0]))


def choose_doors(tokens, path, cells):
    candidates = door_candidates(path, cells)
    if len(candidates) < len(tokens):
        # A long one-cell corridor may contain several equivalent cut tiles;
        # relax to cells with at least one solid opposite pair, still requiring
        # a real straight passage through the door's sector.
        present = {p for _, p in candidates}
        for i, (x, y) in enumerate(path):
            if (x, y) in present:
                continue
            horiz = (x - 1, y) in cells and (x + 1, y) in cells
            vert = (x, y - 1) in cells and (x, y + 1) in cells
            if horiz and ((x, y - 1) not in cells or (x, y + 1) not in cells):
                candidates.append((i, (x, y)))
            elif vert and ((x - 1, y) not in cells or (x + 1, y) not in cells):
                candidates.append((i, (x, y)))
    if len(candidates) < len(tokens):
        raise ValueError(f"only {len(candidates)} door cells for {len(tokens)} doors")
    selected = []
    previous = -1
    for ordinal, token in enumerate(tokens):
        fraction = (ordinal + 1) / (len(tokens) + 1)
        target = round(fraction * (len(path) - 1))
        options = [(abs(i - target), i, p) for i, p in candidates
                   if i > previous and p not in {v[1] for v in selected}]
        if not options:
            options = [(abs(i - target), i, p) for i, p in candidates
                       if p not in {v[1] for v in selected}]
        _, index, cell = min(options)
        selected.append((token, cell, index))
        previous = index
    return selected


def reflow_level(level, trace):
    old_rows = level["rows"]
    original_tokens = [c for row in old_rows for c in row if c in "DGRY"]
    rows = [list(row) for row in trace["rows"]]
    # At the 256-cell scale, a few thin wall lines vanish in raster sampling.
    # Restore the service-gate jambs and the two narrow reactor doorways from
    # the minimap's visible choke points; this is an authored approximation.
    if level["name"] == "THE UNDERGROUND BASE":
        for x, y, token in ((6, 3, "#"), (9, 12, "#"), (8, 14, "."),
                            (7, 15, "#"), (9, 15, "#")):
            rows[y][x] = token
    start = tuple(trace["start"])
    exit_cell = tuple(trace["exit"])
    cells, parents = graph(rows, start)
    if exit_cell not in parents:
        raise ValueError((level["name"], "exit is disconnected"))
    path = shortest_path(parents, exit_cell)
    doors = choose_doors(original_tokens, path, cells)

    # Keep one authored raised tile on the main route for the campaign's
    # mandatory jump tutorial, and put it outside door/key landings.
    reserved = {start, exit_cell}
    for _, cell, _ in doors:
        reserved.add(cell)
    p_index = round((len(path) - 1) * 0.68)
    platform = choose_nearest_path(path, p_index, reserved)
    if level["name"] == "THE UNDERGROUND BASE" and (7, 20) in cells and (7, 20) not in reserved:
        # The minimap's bottom exit is a narrow throat; keep its approach as
        # the deliberate raised jump so a side-room shortcut cannot skip it.
        platform = (7, 20)
    reserved.add(platform)

    # Keys belong before the corresponding locked doors on the start-to-exit
    # route. The minimap itself does not encode colors or pickup locations.
    items = [list(entry) for entry in level.get("items", [])]
    # Re-applying the trace is idempotent: retain the original two-card cap
    # per colour rather than accumulating new keys on each conversion.
    unique_items, seen_keys = [], {}
    for entry in items:
        if entry[0] in LOCK_FOR_KEY:
            # The authored mission has at most two spare cards of each type;
            # cap at that original count while keeping conversion idempotent.
            seen_keys[entry[0]] = seen_keys.get(entry[0], 0) + 1
            if seen_keys[entry[0]] > 2:
                continue
        unique_items.append(entry)
    items = unique_items
    key_entries = [entry for entry in items if entry[0] in LOCK_FOR_KEY]
    placed_items = []
    previous_key_index = -1
    for token, cell, door_index in doors:
        key_kind = KEY_FOR_LOCK.get(token)
        if key_kind is None:
            continue
        item = next((entry for entry in key_entries if entry[0] == key_kind), None)
        if item is None:
            item = [key_kind, 0, 0]
            items.append(item)
            key_entries.append(item)
        key_index = max(previous_key_index + 3, door_index - max(4, len(path) // 12))
        key_index = min(key_index, door_index - 1)
        if key_index <= previous_key_index:
            key_index = previous_key_index + 1
        key_cell = choose_nearest_path(path, key_index, reserved)
        reserved.add(key_cell)
        item[1], item[2] = key_cell
        placed_items.append(item)
        previous_key_index = key_index

    ordered_cells = sorted(cells, key=lambda p: (p[1], p[0]))

    def distribute(entries, excluded=()):
        placed = []
        excluded = set(excluded)
        for n, entry in enumerate(entries):
            target_index = round((n + 1) * (len(ordered_cells) - 1) / (len(entries) + 1))
            cell = choose_nearest_cell(cells, ordered_cells[target_index], reserved | excluded)
            reserved.add(cell)
            entry[1], entry[2] = cell
            placed.append(entry)
        return placed

    props = [list(entry) for entry in level.get("props", [])]
    if level["name"] == "THE UNDERGROUND BASE":
        # Put consoles/barrels in roomy side bays rather than on the central
        # mission route; reserve these before placing pickups and monsters.
        anchors = ((16, 1), (18, 2), (1, 4), (15, 11), (5, 14), (2, 17))
        props = props[:len(anchors)]
        for prop, (x, y) in zip(props, anchors):
            if (x, y) not in cells or (x, y) in reserved:
                raise ValueError(f"unsafe M03 prop anchor {(x, y)}")
            prop[1], prop[2] = x, y
            reserved.add((x, y))

    remaining_items = [entry for entry in items if entry not in placed_items]
    distribute(remaining_items)
    monsters = distribute([list(entry) for entry in level.get("monsters", [])])

    for x, y in reserved:
        if rows[y][x] not in "SE":
            rows[y][x] = "."
    rows[start[1]][start[0]] = "S"
    rows[exit_cell[1]][exit_cell[0]] = "E"
    rows[platform[1]][platform[0]] = "P"
    for token, (x, y), _ in doors:
        rows[y][x] = token

    lights = []
    for n, light in enumerate(level.get("lights", [])):
        target_index = round((n + 1) * (len(ordered_cells) - 1) / (len(level["lights"]) + 1))
        cell = choose_nearest_cell(cells, ordered_cells[target_index], reserved)
        reserved.add(cell)
        lights.append([cell[0], cell[1], *light[2:]])

    level["rows"] = ["".join(row) for row in rows]
    level["monsters"] = monsters
    level["items"] = items
    level["props"] = props
    level["lights"] = lights
    if "fences" in level:
        level["fences"] = []
    if "door_steps" in level:
        level["door_steps"] = []
    for field in ("height_overrides", "stair_flights", "moving_platforms", "roofs",
                  "facade_windows"):
        if field in level:
            level[field] = []
    return len(cells), len(path), doors


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--levels", nargs="+", type=int, default=[3])
    args = parser.parse_args()
    levels = json.loads(CAMPAIGN_PATH.read_text())
    traces = json.loads(TRACE_PATH.read_text())
    for index in args.levels:
        level = levels[index - 1]
        count, route, doors = reflow_level(level, traces[str(index)])
        print(f"M{index:02d}: {count} cells, {route - 1} route steps, doors={[(t, p) for t,p,i in doors]}")
    CAMPAIGN_PATH.write_text(json.dumps(levels, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
