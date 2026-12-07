#!/usr/bin/env python3
"""Check authored tree atlas/UVs and the appended original palm mesh."""
from pathlib import Path
import hashlib
import struct
import sys
root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root/'tools'))
from tree_model import build_tree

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
pal=(root/'res/pal.bin').read_bytes()
palette=[tuple(pal[i:i+3]) for i in range(0,768,3)]
vc,tris,frames,_,tex,h=build_tree(palette)
tree=models[43]
assert (tree[0],tree[1],tree[2],tree[3])==(vc,len(tris),1,h)
assert tree[4]==tex and h==128
assert len(set(tex[:4096]))>=8 and len(set(tex[4096:]))>=8
assert 0 not in tex and 255 not in tex
for n in range(tree[1]):
    u0,u1,u2,v0,v1,v2=struct.unpack_from('>BBBHHH',tree[5],n*29+20)
    assert max(u0,u1,u2)<64 and max(v0,v1,v2)<h
assert any(struct.unpack_from('>HHH',tree[5],n*29+23)[0]>=64 for n in range(tree[1]))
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
print('Authored tree atlas/UVs and original palm geometry, atlas and sky height verified')
