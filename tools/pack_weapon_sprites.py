#!/usr/bin/env python3
"""Pack RGBA renders into compact, lossless, paletted CLDC sprite resources."""
import argparse
import struct
from pathlib import Path
from PIL import Image

parser = argparse.ArgumentParser()
parser.add_argument('input', type=Path)
parser.add_argument('output', type=Path)
args = parser.parse_args()
durations = tuple(int(line) for line in (args.input / 'durations.txt').read_text().splitlines())
if len(durations) != 6 or any(duration <= 0 for duration in durations):
    raise SystemExit('Invalid weapon durations')
files = sorted(args.input.glob('*/*.png'))
expected = 4 * sum(duration + 1 for duration in durations)
if len(files) != expected:
    raise SystemExit('Expected %d renders, got %d' % (expected, len(files)))
total = max_colors = 0
for source in files:
    img = Image.open(source).convert('RGBA')
    box = img.getbbox()
    if box is None:
        raise SystemExit('Empty weapon sprite: ' + str(source))
    x, y, x2, y2 = box
    img = img.crop(box)
    palette = [(0, 0, 0)]
    indexes = {}
    values = []
    for r, g, b, alpha in img.getdata():
        if alpha == 0:
            values.append(0)
        elif alpha == 255:
            rgb = (r, g, b)
            if rgb not in indexes:
                indexes[rgb] = len(palette)
                palette.append(rgb)
            values.append(indexes[rgb])
        else:
            raise ValueError('Unexpected partial alpha in ' + str(source))
    if len(palette) > 65535:
        raise ValueError('Too many sprite colours')
    nbytes = 1 if len(palette) <= 256 else 2
    # The second half of the shot cycle is the visual reload/recovery: the
    # weapon lowers and returns, without changing the game's ammo rules.
    slot, frame, flash = map(int, source.stem.split('_'))
    duration = durations[slot]
    dip = 0
    if frame > 0:
        phase = frame - 1
        mid = (duration + 1) // 2
        if phase >= mid:
            tail = max(1, duration - mid)
            # Triangle wave, with idle restored immediately after cooldown.
            progress = phase - mid + 1
            dip = min(progress, tail - progress + 1) * (18 if source.parent.name == '0' else 9) // ((tail + 1) // 2)
    header = struct.pack('>4shhHHHB', b'WSP1', x - 8, y - 8 + dip, x2 - x, y2 - y, len(palette), nbytes)
    pixels = bytes(values) if nbytes == 1 else b''.join(struct.pack('>H', v) for v in values)
    dest = args.output / source.parent.name / (source.stem + '.bin')
    dest.parent.mkdir(parents=True, exist_ok=True)
    data = header + b''.join(bytes(rgb) for rgb in palette) + pixels
    dest.write_bytes(data)
    total += len(data)
    max_colors = max(max_colors, len(palette))
print('Packed %d lossless sprites (%d uncompressed bytes; max %d colours)' % (len(files), total, max_colors))
