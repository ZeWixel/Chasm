#!/usr/bin/env python3
"""Crop baked RGBA weapon PNGs and save their editable display offsets."""
import argparse
from pathlib import Path
from PIL import Image

parser = argparse.ArgumentParser()
parser.add_argument('input', type=Path)
parser.add_argument('output', type=Path)
args = parser.parse_args()
durations = tuple(int(line) for line in (args.input / 'durations.txt').read_text().splitlines())
files = sorted(args.input.glob('*/*.png'))
def selected_frames(duration):
    frames = list(range(1, duration + 1, 2))
    if duration % 2 == 0:
        frames[-1] = duration
    return [0] + frames

expected = {f'{size}/{slot}_{frame}_{flash}.png'
            for size in range(2) for slot, duration in enumerate(durations)
            for frame in selected_frames(duration) for flash in range(2)}
if len(durations) != 6 or {str(f.relative_to(args.input)) for f in files} != expected:
    raise SystemExit('Unexpected weapon frame set')
lines = ['# size slot frame flash x y; pixels are in the PNG with the same name']
for source in files:
    image = Image.open(source).convert('RGBA')
    box = image.getbbox()
    if box is None: raise SystemExit('Empty weapon sprite: ' + str(source))
    x, y, x2, y2 = box
    slot, frame, flash = map(int, source.stem.split('_'))
    duration = durations[slot]
    dip = 0
    if frame > 0:
        phase = frame - 1
        mid = (duration + 1) // 2
        if phase >= mid:
            tail = max(1, duration - mid)
            progress = phase - mid + 1
            dip = min(progress, tail - progress + 1) * (18 if source.parent.name == '0' else 9) // ((tail + 1) // 2)
    target = args.output / source.parent.name / source.name
    target.parent.mkdir(parents=True, exist_ok=True)
    image.crop(box).save(target, optimize=True)
    lines.append(f'{source.parent.name} {slot} {frame} {flash} {x - 8} {y - 8 + dip}')
# Remove stale generated frames from earlier, denser bakes only after all new
# frames were written. Leave unrelated user assets alone.
for old in args.output.glob('*/*.png'):
    parts = old.stem.split('_')
    if old.parent.name in ('0', '1') and len(parts) == 3 and all(p.isdigit() for p in parts) and str(old.relative_to(args.output)) not in expected:
        old.unlink()
(args.output / 'offsets.txt').write_text('\n'.join(lines) + '\n', encoding='ascii')
print('Wrote %d editable PNG sprites and offsets' % len(files))
