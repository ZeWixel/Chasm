#!/usr/bin/env python3
"""Check original vase and palm meshes."""
from pathlib import Path
import hashlib
import struct
import sys
root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root/'tools'))


packed=(root/'res/models.bin').read_bytes()
pos=2; count=struct.unpack_from('>H',packed,0)[0]
assert count == 46
models=[]
def mesh(p):
    vc,tc,fc,raw_h=struct.unpack_from('>4H',packed,p); p+=8
    width=32 if raw_h & 0x8000 else 64
    h=raw_h & 0x7fff
    tex=packed[p:p+width*h]; p+=width*h
    tris=packed[p:p+29*tc]; p+=29*tc
    frames=packed[p:p+6*vc*fc]; p+=6*vc*fc
    return p, (vc,tc,fc,h,tex,tris,frames)
for i in range(count):
    pos,model=mesh(pos); models.append(model)
    subs=packed[pos];pos+=1
    for _ in range(subs): pos,_=mesh(pos)
assert pos==len(packed)
vase=models[43]
raw_vase=(root/'found-models/VASE.3O').read_bytes()
nv,np,th=struct.unpack_from('<3H',raw_vase,0x4800)
assert (vase[0],vase[3])==(nv,th)==(49,215)
assert vase[4]==raw_vase[0x4806:0x4806+64*th]
raw_vertices=[struct.unpack_from('<hhh',raw_vase,0x3200+6*i) for i in range(nv)]
zmin=min(v[2] for v in raw_vertices)
assert [struct.unpack_from('>hhh',vase[6],6*i) for i in range(nv)]==[(x,y,z-zmin) for x,y,z in raw_vertices]
raw=(root/'found-models/PALM.3O').read_bytes()
assert hashlib.sha256(raw).hexdigest()=='107774276c1042531075798d0e9167f78ab87ed937e8d23c17e697cc8822d8b4'
vertices,polys,height=struct.unpack_from('<3H',raw,0x4800)
palm=models[45]
assert (palm[0],palm[2],palm[3])==(vertices,1,height)
assert palm[4]==raw[0x4806:0x4806+64*height]
rawvertices=[struct.unpack_from('<hhh',raw,0x3200+6*i) for i in range(vertices)]
zmin=min(v[2] for v in rawvertices)
expected=[(int(x*.75),int(y*.75),int((z-zmin)*.75)) for x,y,z in rawvertices]
actual=[struct.unpack_from('>hhh',palm[6],6*i) for i in range(vertices)]
assert actual==expected
assert max(v[2] for v in actual)*1792/65536 < 128
print('Original vase and palm geometry, atlas and sky height verified')
