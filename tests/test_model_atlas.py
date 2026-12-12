#!/usr/bin/env python3
"""Large model textures are halved once; small textures remain untouched."""
import struct
import hashlib
from pathlib import Path
import sys
root=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(root/'tools'))
from model_atlas import reduce_pack
from png_to_bmp4 import read_png


def mesh(height, is_sub=False):
    data=bytearray(struct.pack('>HHHH',3,1,1,height))
    if height: data.extend(bytes((x + y*5) % 254 + 1 for y in range(height) for x in range(64)))
    tri=bytearray(29);tri[:3]=bytes((0,1,2));tri[20:23]=bytes((0,31,63))
    for i,v in enumerate((0,255,256)): struct.pack_into('>H',tri,23+2*i,v)
    data.extend(tri);data.extend(bytes(18))
    return bytes(data)

for height in (255,256,257,258,799):
    parent=mesh(height);sub=mesh(0,True)
    src=struct.pack('>H',1)+parent+bytes([1])+sub
    result=reduce_pack(src)
    assert reduce_pack(src, preserve_ids=(0,))==src
    assert reduce_pack(result)==result
    if height<=256:
        assert result==src
        continue
    h=(height+1)//2
    assert struct.unpack_from('>H',result,8)[0]==0x8000|h
    tex=result[10:10+32*h]
    assert tex==bytes(src[10+(y*2)*64+x*2] for y in range(h) for x in range(32))
    tri=10+32*h
    assert result[tri+20:tri+23]==bytes((0,31,63))
    assert struct.unpack_from('>3H',result,tri+23)==(0,255,256)
    subtri=tri+29+18+1+8
    assert result[subtri+20:subtri+23]==bytes((0,31,63))
    assert struct.unpack_from('>3H',result,subtri+23)==(0,255,256)


# Covered 2x2 blocks do not become holes due to a transparent first sample;
# entirely transparent blocks stay transparent. This prevents pale seams while
# preserving deliberately empty texture space.
src=bytearray(struct.pack('>H',1)+mesh(258)+bytes([0]))
src[10:14]=bytes([0,42,0,0]);src[10+64:10+68]=bytes([42,0,0,0])
r=reduce_pack(bytes(src))
assert r[10]==42 and r[11]==0

# Sizes of the original 64-wide archive-derived and authored atlases.
heights=[912,799,360,376,851,934,757,989,912,1001,891,377,876,461,53,205,439,26,252,563,646,79,508,325,53,205,347,112,112,340,249,404,1019,66,53,75,128,1013,66,390,404,0,64,215,244,230]
pack=(root/'res/models.bin').read_bytes();assert reduce_pack(pack, preserve_ids=range(11,17))==pack
weapon_hashes = (
    '770c73e155ea8db67c50d44cfddfe653a1394caa0cee28eb041c85f632fb4fe5',
    '498441cb15b59fac881106d19a33f49b0b86dd00bf1988ddbfb67e3a570cb3d1',
    'bdd8b174eb04a63214ac53c38770a671c62347636570905fbdfd6bdedafcc498',
    'd42bf6f91c34d25db710af2bc360ab6d7a7a302db7156be82d3b77cd3a7194a3',
    '770b55ef5dc5538ea446b322486404940fcabd12100ce1e5dc74d44b0f47643e',
    '6629df775837df9b69ee48b92b5173eb992a8b519c359b20cd007edfc0baba40',
)
pos=2
for i,old_h in enumerate(heights):
    vc,tc,fc,raw_h=struct.unpack_from('>4H',pack,pos);pos+=8
    width=32 if raw_h&0x8000 else 64;h=raw_h&0x7fff
    assert (width,h)==((32,(old_h+1)//2) if old_h>256 and not 11<=i<=16 else (64,old_h)),(i,width,h,old_h)
    if 11 <= i <= 16:
        assert hashlib.sha256(pack[pos:pos+width*h]).hexdigest()==weapon_hashes[i-11], ('original weapon atlas changed',i)
    if h:
        png=root/'res/open/textures/models'/('model_%02d.png'%i)
        w,ph,_=read_png(str(png));assert (w,ph)==(width,h),(i,w,ph,width,h)
    pos+=width*h+tc*29+vc*fc*6
    subs=pack[pos];pos+=1
    for _ in range(subs):
        svc,stc,sfc,sh=struct.unpack_from('>4H',pack,pos);pos+=8
        assert sh==0
        pos+=stc*29+svc*sfc*6
assert pos==len(pack)
print('Model atlas threshold, 2D downsampling, UVs, odd rows, limbs, PNGs and idempotence OK')
