#!/usr/bin/env python3
"""Check the packaged campaign dependency closure and compact weapon frame set."""
import json
import subprocess
import tempfile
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
    included = {n for n in names if n.startswith('textures/') and n.endswith(('.bmp','.c3m'))}
    assert included == textures | manifest_paths, included - textures - manifest_paths
    assert not any('/custom/' in n or '/shared/' in n for n in included), 'legacy texture directories remain in JAR'
    assert all(not path.startswith('/textures/custom/') and '/shared/' not in path
               for path in textures | manifest_paths), 'legacy texture path in a manifest'
    assert not any(n.startswith('levels/procs') or n in ('ui.bin','hud_icons.bin') for n in names)
    assert z.read('platform.bmp') == (root/'res/platform.bmp').read_bytes()
    assert {'open/models/models.json', 'open/levels/levels.json', 'open/palette.txt'} <= names
    assert {'episodes/episode%d.png' % n for n in range(1,5)} <= names
    assert len({z.read('episodes/episode%d.png' % n) for n in range(1,5)}) == 4
    assert 'chasm/ViewportScaler.class' not in names
    assert b'javax/microedition/lcdui/game/GameCanvas' not in z.read('chasm/ChasmCanvas.class')
    # Runtime records 11..16 are empty, but later IDs and all world models
    # remain byte-for-byte unchanged. JSON must not hide a second copy.
    def records(data):
        n=struct.unpack_from('>H',data)[0]; pos=2; result=[]
        def mesh_end(p):
            vc,tc,fc,h=struct.unpack_from('>HHHH',data,p)
            width=32 if h&0x8000 else 64
            return p+8+width*(h&0x7fff)+29*tc+6*vc*fc
        for i in range(n):
            start=pos;pos=mesh_end(pos);subs=data[pos];pos+=1
            for _ in range(subs):pos=mesh_end(pos)
            result.append(data[start:pos])
        assert pos==len(data)
        return result
    source=records((root/'res/models.bin').read_bytes())
    runtime=records(z.read('models.bin'))
    assert len(source)==len(runtime)
    assert all(runtime[i]==bytes(9) for i in range(11,17))
    assert all(runtime[i]==source[i] for i in range(len(source)) if i not in range(11,17))
    for i in range(11,17):
        assert 'open/textures/models/model_%02d.png' % i not in names
    doc=json.loads(z.read('open/models/models.json'))
    for i in range(11,17):
        m=doc['models'][i]
        assert m['vertex_count']==0 and not m['frames'] and not m['triangles'] and not m['fallback_indices_base64'] and not m['submodels']
    with tempfile.TemporaryDirectory() as tmp:
        path=Path(tmp);(path/'models.json').write_bytes(z.read('open/models/models.json'))
        subprocess.run(['python3', str(root/'res/open/tools/models_json.py'), 'import', str(path/'models.json'),str(path/'models.bin')],check=True)
        assert (path/'models.bin').read_bytes()==z.read('models.bin')
    durations = [5, 11, 3, 9, 8, 14]
    expected = set()
    for size in range(2):
        for slot, duration in enumerate(durations):
            frames = list(range(1, duration + 1, 2))
            if duration % 2 == 0: frames[-1] = duration
            for frame in [0] + frames:
                expected.add('weapon_sprites/%d/%d_%d.png' % (size,slot,frame))
    actual = {n for n in names if n.startswith('weapon_sprites/') and n.endswith('.png')}
    assert len(expected) == 66 and actual == expected, (actual - expected, expected - actual)
    assert all(z.read(n)==(root/'res'/n).read_bytes() for n in expected), 'packaged sprites differ from source'
    lines = z.read('weapon_sprites/offsets.txt').decode('ascii').splitlines()
    offsets = set()
    for line in lines:
        if not line.strip() or line.startswith('#'): continue
        size,slot,frame,x,y = map(int,line.split())
        name = 'weapon_sprites/%d/%d_%d.png' % (size,slot,frame)
        assert name not in offsets
        offsets.add(name)
    assert offsets == expected
    size = jar.stat().st_size
    jad = (root / 'releases/ChasmTheRift.jad').read_text()
    assert 'MIDlet-Jar-Size: %d\n' % size in jad
print('JAR: 16 campaign dependency closures, 66 weapon PNGs, offsets and JAD size OK')
