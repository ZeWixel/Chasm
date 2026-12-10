#!/usr/bin/env python3
"""Restore the six original full-resolution weapon atlases without rebuilding other assets.

Reads the same shareware CSM.BIN as build_assets.py. Retains mesh geometry,
UVs, animations, and all non-weapon assets. Re-export JSON and weapon PNGs so
editable and binary copies agree. Re-bake sprites afterwards.
"""
import importlib.util
from pathlib import Path
import struct
import sys
from export_open_assets import png

root = Path(__file__).resolve().parents[1]
archive = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('/tmp/ChasmTheRift/CSM.BIN')
raw = archive.read_bytes()
assert raw[:4] == b'CSid'
count = struct.unpack_from('<H', raw, 4)[0]
entries = {}
for i in range(count):
    rec = raw[6+i*21:27+i*21]
    name = rec[1:1+rec[0]].split(b'\0')[0].decode('ascii').strip().upper()
    size, offset = struct.unpack_from('<II', rec, 13)
    entries[name] = raw[offset:offset+size]
names = ('OGUN6.3O','RIF_H5.3O','V8H.3O','DISK.3O','CROSS.3O','GR4.3O')
textures = {}
for i, name in enumerate(names, 11):
    source=entries[name]
    height=struct.unpack_from('<H',source,0x4804)[0] & 1023
    texture=source[0x4806:0x4806+64*height]
    assert height and len(texture)==64*height
    textures[i]=(height,texture)

path=root/'res/models.bin'; data=path.read_bytes(); pos=2
model_count=struct.unpack_from('>H',data)[0]; output=bytearray(data[:2])
for i in range(model_count):
    vc,tc,fc,raw_h=struct.unpack_from('>HHHH',data,pos)
    height=raw_h & 0x7fff;width=32 if raw_h&0x8000 else 64
    start=pos+8;end=start+width*height; end_mesh=end+29*tc+6*vc*fc
    if i in textures:
        orig_h,tex=textures[i]
        assert (height == orig_h if width==64 else height==(orig_h+1)//2), (i,height,orig_h)
        output.extend(struct.pack('>HHHH',vc,tc,fc,orig_h));output.extend(tex);output.extend(data[end:end_mesh])
    else: output.extend(data[pos:end_mesh])
    pos=end_mesh
    subs=data[pos];output.append(subs);pos+=1
    for _ in range(subs):
        vc,tc,fc,raw_h=struct.unpack_from('>HHHH',data,pos)
        h=raw_h & 0x7fff;w=32 if raw_h&0x8000 else 64
        end=pos+8+w*h+29*tc+6*vc*fc
        output.extend(data[pos:end]);pos=end
assert pos==len(data)
path.write_bytes(output)
palette=(root/'res/pal.bin').read_bytes()
for i,(h,tex) in textures.items():
    rgba=bytearray()
    for v in tex:
        rgba.extend(b'\0\0\0\0' if v in (0,255) else palette[v*3:v*3+3]+b'\xff')
    png(root/'res/open/textures/models'/('model_%02d.png'%i),64,h,rgba)
script=root/'res/open/tools/models_json.py'
spec=importlib.util.spec_from_file_location('models_json',script); module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
module.export_models(path,root/'res/open/models/models.json')
print('Restored original weapon atlas dimensions:', [(i,h) for i,(h,_) in textures.items()])
