#!/usr/bin/env python3
"""Remove unused stock material files from the staging directory, not res/."""
import posixpath
import struct
import sys
from pathlib import Path

root = Path(sys.argv[1]).resolve()

def resolve(base, path):
    name = posixpath.normpath(path.lstrip('/') if path.startswith('/') else posixpath.join(base, path))
    if name == '..' or name.startswith('../') or name.startswith('/'):
        raise ValueError('Resource escapes JAR: ' + path)
    return name

levels = sorted((root / 'levels').glob('level*.c3b'))
if not levels:
    raise SystemExit('No campaign levels found; refusing to prune')
used = set()
for level in levels:
    data = level.read_bytes()
    if len(data) < 26 or data[:4] != b'C3B1':
        raise ValueError('Unexpected level header: ' + str(level))
    length = struct.unpack_from('<H', data, 24)[0]
    if not length or len(data) < 26 + length:
        raise ValueError('Invalid material path: ' + str(level))
    used.add(resolve('levels', data[26:26+length].decode('utf-8')))

for manifest in list(used):
    path = root / manifest
    if not path.is_file(): raise FileNotFoundError(path)
    for line in path.read_text(encoding='utf-8').splitlines():
        line = line.strip()
        if not line or line.startswith('#') or '=' not in line: continue
        key, value = (x.strip() for x in line.split('=', 1))
        if key.startswith(('wall.', 'flat.', 'sprite.')) and not key.startswith(('wall.anim.', 'flat.anim.')) or key == 'sky':
            # Animation declarations contain lists of slots, not resource paths.
            if value.lower().endswith('.bmp'):
                texture = resolve(posixpath.dirname(manifest), value)
                if not (root / texture).is_file(): raise FileNotFoundError(root / texture)
                used.add(texture)

removed = []
for path in (root / 'textures/custom').rglob('*'):
    if path.is_file() and path.suffix.lower() in ('.c3m', '.bmp') and path.relative_to(root).as_posix() not in used:
        path.unlink()
        removed.append(path)
print('Removed %d unreferenced stock material/texture files from JAR staging' % len(removed))
