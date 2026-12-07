#!/usr/bin/env python3
"""Export editable PNG UI/model atlases and JSON mesh/level sources (stdlib only)."""
import importlib.util
from pathlib import Path
import shutil
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'res'

def png(path, w, h, rgba):
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
    raw = b''.join(b'\0' + bytes(rgba[y*w*4:(y+1)*w*4]) for y in range(h))
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0)) + chunk(b'IDAT',zlib.compress(raw,9)) + chunk(b'IEND',b'')
    path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(data)

def export_assets():
    pal = (RES/'pal.bin').read_bytes()
    colors = [pal[i*3:i*3+3] + bytes((255,)) for i in range(256)]
    (RES/'open').mkdir(parents=True, exist_ok=True)
    (RES/'open/palette.txt').write_text(''.join('%02X%02X%02X\n' % tuple(pal[i*3:i*3+3]) for i in range(256)), encoding='ascii')
    def image(path, w, h, data, holes):
        rgba=bytearray()
        for v in data: rgba.extend(b'\0\0\0\0' if v in holes else colors[v])
        png(path,w,h,rgba)
    for name, paths in [('ui.bin',['ui/logo_128x76.png','ui/tile_64x64.png','ui/hud_160x32.png']),
                        ('hud_icons.bin',['hud/hp.png','hud/armor.png','hud/ammo.png'])]:
        d=(RES/name).read_bytes(); pos=0
        for path in paths:
            w,h=struct.unpack_from('>HH',d,pos);pos+=4
            image(RES/'open/graphics'/path,w,h,d[pos:pos+w*h],(255,));pos+=w*h
        if pos != len(d): raise ValueError('Invalid '+name)
    d=(RES/'models.bin').read_bytes(); count=struct.unpack_from('>H',d,0)[0];pos=2
    def mesh(pos, model_id):
        vc,tc,fc,raw_h=struct.unpack_from('>HHHH',d,pos);pos+=8
        width = 32 if raw_h & 0x8000 else 64
        h=raw_h & 0x7fff
        if h:
            texture=d[pos:pos+width*h];pos+=width*h
            if model_id is not None: image(RES/'open/textures/models'/('model_%02d.png'%model_id),width,h,texture,(0,255))
        return pos+tc*29+vc*fc*6
    for i in range(count):
        pos=mesh(pos,i);n=d[pos];pos+=1
        for _ in range(n): pos=mesh(pos,None)
    if pos!=len(d): raise ValueError('Invalid models.bin')
    script=RES/'open/tools/models_json.py'
    spec=importlib.util.spec_from_file_location('models_json',script);module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
    (RES/'open/models').mkdir(parents=True,exist_ok=True)
    module.export_models(RES/'models.bin',RES/'open/models/models.json')
    (RES/'open/levels').mkdir(parents=True,exist_ok=True)
    shutil.copyfile(ROOT/'tools/campaign/levels.json',RES/'open/levels/levels.json')
    print('Exported editable UI, model textures, model JSON and campaign source')

if __name__=='__main__': export_assets()
