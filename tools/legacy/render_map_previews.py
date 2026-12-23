#!/usr/bin/env python3
"""Render full-map reference thumbnails from the retained original-map grids.

The files map1.bin, map2.bin and map3.bin use the legacy J2ME map payload:
spawn/exit header, 64x64 cell types, three 64x64 signed-height arrays, five
64x64 byte layers, then entity lists. They preserve the layouts extracted
from MAP.01, MAP.05 and MAP.06 respectively; they are not minimap screenshots.
"""
from collections import deque
from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "reference_maps"
SIZE = 64
COUNT = SIZE * SIZE
HEADER_SIZE = 7 + COUNT + COUNT * 11
SCALE = 10
COLORS = {
    "outside": (18, 24, 31),
    "floor": (220, 213, 194),
    "wall": (62, 74, 85),
    "door": (231, 164, 60),
    "window": (80, 171, 174),
    "exit": (45, 132, 211),
    "start": (39, 157, 111),
    "monster": (213, 66, 66),
    "item": (70, 150, 197),
    "red_key": (209, 65, 65),
    "green_key": (68, 171, 92),
    "blue_key": (62, 123, 209),
}


def png_chunk(kind, data):
    return (struct.pack(">I", len(data)) + kind + data +
            struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff))


def write_png(path, width, height, rgb):
    rows = b"".join(b"\0" + rgb[y * width * 3:(y + 1) * width * 3]
                    for y in range(height))
    data = (b"\x89PNG\r\n\x1a\n" +
            png_chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)) +
            png_chunk(b"IDAT", zlib.compress(rows, 9)) + png_chunk(b"IEND", b""))
    path.write_bytes(data)


def cell_index(x, y):
    return x + y * SIZE


def read_map(path):
    data = path.read_bytes()
    if len(data) < HEADER_SIZE:
        raise ValueError(f"{path.name}: truncated map payload")
    spawn_x, spawn_y, spawn_angle, exit_x, exit_y = struct.unpack_from(">HHBBB", data)
    off = 7
    cells = data[off:off + COUNT]
    off += COUNT
    # Heights are retained in the source payload; the plan view is a 2D map.
    off += COUNT * 6
    off += COUNT * 5

    def read_u16():
        nonlocal off
        value, = struct.unpack_from(">H", data, off)
        off += 2
        return value

    monsters = []
    for _ in range(read_u16()):
        kind, x, y, angle = struct.unpack_from(">BHHB", data, off)
        off += 6
        monsters.append((kind, x >> 8, y >> 8))
    items = []
    for _ in range(read_u16()):
        kind, x, y = struct.unpack_from(">BHH", data, off)
        off += 5
        items.append((kind, x >> 8, y >> 8))
    props = []
    for _ in range(read_u16()):
        kind, x, y, angle = struct.unpack_from(">BHHB", data, off)
        off += 6
        props.append((kind, x >> 8, y >> 8))
    if off != len(data):
        raise ValueError(f"{path.name}: unexpected trailing data ({len(data) - off} bytes)")

    start = (spawn_x >> 8, spawn_y >> 8)
    reachable = {start}
    queue = deque([start])
    while queue:
        x, y = queue.popleft()
        for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if 0 <= nx < SIZE and 0 <= ny < SIZE and cells[cell_index(nx, ny)] != 1 and (nx, ny) not in reachable:
                reachable.add((nx, ny))
                queue.append((nx, ny))
    # Keep a one-cell wall margin around the connected map, excluding the
    # unrelated blank/editor canvas outside its outer boundary.
    visible = set(reachable)
    for x, y in tuple(reachable):
        for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
            if 0 <= nx < SIZE and 0 <= ny < SIZE and cells[cell_index(nx, ny)] == 1:
                visible.add((nx, ny))
    xs = [x for x, y in visible]
    ys = [y for x, y in visible]
    bounds = min(xs), min(ys), max(xs), max(ys)
    x0, y0, x1, y1 = bounds

    marker_cells = {}
    for kind, x, y in monsters:
        if (x, y) in reachable:
            marker_cells[(x, y)] = COLORS["monster"]
    for kind, x, y in items:
        if (x, y) in reachable:
            key_color = {27: "red_key", 28: "green_key", 29: "blue_key"}.get(kind)
            marker_cells[(x, y)] = COLORS[key_color or "item"]
    marker_cells[start] = COLORS["start"]
    marker_cells[(exit_x, exit_y)] = COLORS["exit"]

    width, height = (x1 - x0 + 1) * SCALE, (y1 - y0 + 1) * SCALE
    image = bytearray(COLORS["outside"] * (width * height))
    for x, y in visible:
        kind = cells[cell_index(x, y)]
        color = {0: COLORS["floor"], 1: COLORS["wall"], 2: COLORS["door"],
                 3: COLORS["window"], 4: COLORS["exit"]}.get(kind, COLORS["outside"])
        if (x, y) in marker_cells:
            color = marker_cells[(x, y)]
        left, top = (x - x0) * SCALE, (y - y0) * SCALE
        for py in range(top + 1, top + SCALE - 1):
            for px in range(left + 1, left + SCALE - 1):
                i = (py * width + px) * 3
                image[i:i + 3] = bytes(color)
    return width, height, image, len(reachable), bounds


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    source_names = {1: "MAP.01", 2: "MAP.05", 3: "MAP.06"}
    for index, source in source_names.items():
        path = ROOT / f"map{index}.bin"
        width, height, pixels, floor_count, bounds = read_map(path)
        output = OUT / f"{source.lower().replace('.', '-')}.png"
        write_png(output, width, height, pixels)
        print(f"{source}: {floor_count} reachable cells, bounds={bounds}, preview={output.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
