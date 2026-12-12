#!/usr/bin/env python3
"""Remove unused game resources from staging; leave editable source files untouched."""
import importlib.util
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

# First-person weapons are rendered exclusively as pre-baked PNGs. Keep their
# numeric IDs as empty records so every subsequent monster/pickup/prop ID is
# unchanged, but remove mesh, frames and atlas bytes from the runtime pack.
weapon_ids = range(11,17)
pack = root/'models.bin'
data = pack.read_bytes()
count = struct.unpack_from('>H', data)[0]
if count <= 16: raise ValueError('Model pack has no expected weapon IDs')
pos=2; out=bytearray(data[:2])
def mesh_end(pos):
    vc,tc,fc,header=struct.unpack_from('>4H',data,pos)
    w=32 if header & 0x8000 else 64
    end=pos+8+w*(header & 0x7fff)+29*tc+6*vc*fc
    if end>len(data): raise ValueError('Truncated model pack')
    return end
for i in range(count):
    start=pos; pos=mesh_end(pos)
    if pos>=len(data): raise ValueError('Truncated model submodels')
    subcount=data[pos];pos+=1
    for _ in range(subcount): pos=mesh_end(pos)
    if i in weapon_ids:
        out.extend(bytes(9)) # empty mesh and no submodels
        (root/'open/textures/models'/('model_%02d.png' % i)).unlink(missing_ok=True)
    else:
        out.extend(data[start:pos])
if pos!=len(data): raise ValueError('Trailing model pack bytes')
pack.write_bytes(out)
# Editable JSON in the JAR must not retain the removed geometry or fallback
# texels and must still round-trip to the shipped pack. Source JSON is untouched.
script=root/'open/tools/models_json.py'
spec=importlib.util.spec_from_file_location('models_json',script)
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
module.export_models(pack,root/'open/models/models.json')
print('Removed first-person weapon models and six unused atlases from JAR staging')
