#!/usr/bin/env python3
"""Check the packaged campaign dependency closure and compact weapon frame set."""
import posixpath
import struct
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
jar = root / 'releases/ChasmTheRift.jar'
def resolve(base, name):
    return posixpath.normpath(name.lstrip('/') if name.startswith('/') else posixpath.join(base, name))

with zipfile.ZipFile(jar) as z:
    names = set(z.namelist())
    manifest_paths = set()
    for level in range(1, 17):
        name = 'levels/level%d.c3b' % level
        data = z.read(name)
        assert data[:4] == b'C3B1'
        n = struct.unpack_from('<H', data, 24)[0]
        manifest_paths.add(resolve('levels', data[26:26+n].decode('utf-8')))
        assert 'levels/entities%d.bin' % level in names
        assert 'levels/roofs%d.bin' % level in names
        assert 'levels/platforms%d.bin' % level in names
        assert z.read('levels/platforms%d.bin' % level) == (root / ('res/levels/platforms%d.bin' % level)).read_bytes()
        assert z.read('levels/roofs%d.bin' % level) == (root / ('res/levels/roofs%d.bin' % level)).read_bytes()
    textures = set()
    for manifest in manifest_paths:
        assert manifest in names
        for line in z.read(manifest).decode('utf-8').splitlines():
            if '=' not in line or line.lstrip().startswith('#'): continue
            value = line.split('=', 1)[1].strip()
            if value.lower().endswith('.bmp'):
                textures.add(resolve(posixpath.dirname(manifest), value))
    assert textures <= names, textures - names
    included = {n for n in names if n.startswith('textures/custom/') and n.endswith(('.bmp','.c3m'))}
    assert included == textures | manifest_paths, included - textures - manifest_paths
    assert not any(n.startswith('levels/procs') or n in ('ui.bin','hud_icons.bin') for n in names)
    assert z.read('platform.bmp') == (root/'res/platform.bmp').read_bytes()
    assert {'open/models/models.json', 'open/levels/levels.json', 'open/palette.txt'} <= names
    assert {'episodes/episode%d.png' % n for n in range(1,5)} <= names
    assert len({z.read('episodes/episode%d.png' % n) for n in range(1,5)}) == 4
    assert 'chasm/ViewportScaler.class' not in names
    assert b'javax/microedition/lcdui/game/GameCanvas' not in z.read('chasm/ChasmCanvas.class')
    durations = [5, 11, 3, 9, 8, 14]
    expected = set()
    for size in range(2):
        for slot, duration in enumerate(durations):
            frames = list(range(1, duration + 1, 2))
            if duration % 2 == 0: frames[-1] = duration
            for frame in [0] + frames:
                for flash in range(2): expected.add('weapon_sprites/%d/%d_%d_%d.png' % (size,slot,frame,flash))
    actual = {n for n in names if n.startswith('weapon_sprites/') and n.endswith('.png')}
    assert len(expected) == 132 and actual == expected, (actual - expected, expected - actual)
    lines = z.read('weapon_sprites/offsets.txt').decode('ascii').splitlines()
    offsets = set()
    for line in lines:
        if not line.strip() or line.startswith('#'): continue
        size,slot,frame,flash,x,y = map(int,line.split())
        name = 'weapon_sprites/%d/%d_%d_%d.png' % (size,slot,frame,flash)
        assert name not in offsets
        offsets.add(name)
    assert offsets == expected
    size = jar.stat().st_size
    jad = (root / 'releases/ChasmTheRift.jad').read_text()
    assert 'MIDlet-Jar-Size: %d\n' % size in jad
print('JAR: 16 campaign dependency closures, 132 weapon PNGs, offsets and JAD size OK')
