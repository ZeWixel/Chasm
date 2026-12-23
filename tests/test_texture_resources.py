#!/usr/bin/env python3
"""Check migrated texture paths and native-proportion source wall assets."""
import re
import struct
from pathlib import Path

root = Path(__file__).resolve().parents[1]
texture_root = root / 'res/textures'
assert texture_root.is_dir()
assert not (texture_root / 'custom').exists()
assert not (texture_root / 'shared').exists()

originals = sorted((texture_root / 'assets/original').glob('original_*.bmp'))
assert len(originals) >= 40, 'archive-proportion wall set is missing'
for bmp in originals:
    data = bmp.read_bytes()
    assert data[:2] == b'BM'
    width, height = struct.unpack_from('<ii', data, 18)
    dimensions = re.search(r'_(\d+)x(\d+)_', bmp.name)
    assert dimensions and (width, height) == tuple(map(int, dimensions.groups())), bmp
    assert 1 <= width <= 256 and 1 <= height <= 256, bmp

for name, dimensions in (('door.bmp', (64, 128)), ('fence.bmp', (64, 72))):
    data = (texture_root / 'campaign' / name).read_bytes()
    assert struct.unpack_from('<ii', data, 18) == dimensions, name

manifests = sorted(texture_root.rglob('*.c3m'))
assert manifests
used_originals = set()
for manifest in manifests:
    text = manifest.read_text()
    assert 'textures/custom/' not in text and '/shared/' not in text, manifest
    for line in text.splitlines():
        if '=' not in line or line.startswith('#'):
            continue
        key, value = (part.strip() for part in line.split('=', 1))
        if key.startswith('wall.') and value.startswith('/textures/assets/original/'):
            asset = root / 'res' / value.lstrip('/')
            assert asset.is_file(), asset
            used_originals.add(asset)
assert used_originals, 'no wall slots use original-proportion archive art'
legacy_wall_assets = set()
for manifest in manifests:
    for line in manifest.read_text().splitlines():
        if line.startswith('wall.') and (match := re.search(r'/t([0-9a-f]{16})\.bmp$', line)):
            legacy_wall_assets.add(match.group(1))
assert not legacy_wall_assets, 'a wall slot still points to a flattened shared-era image'

brick = '/textures/assets/original/original_BRICKW_64x128_2e0e4ac4d56aec2a.bmp'
for name in ('materials', 'egypt', 'medieval', 'future'):
    lines = (texture_root / 'campaign' / (name + '.c3m')).read_text().splitlines()
    assert 'wall.42=' + brick in lines, name
    if name == 'materials':
        assert 'wall.1=' + brick in lines

for level in sorted((root / 'res/levels').glob('level*.c3b')):
    data = level.read_bytes()
    assert data[:4] == b'C3B1'
    length = struct.unpack_from('<H', data, 24)[0]
    material_path = data[26:26 + length].decode('utf-8')
    assert '/textures/custom/' not in material_path
    manifest = root / 'res' / material_path.lstrip('/')
    assert manifest.is_file(), (level, material_path)

print('Texture resources: plain textures path, migrated manifests, and original wall proportions OK')
