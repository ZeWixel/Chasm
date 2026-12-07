"""Authored temperate tree, with a hand-authored indexed bark/foliage atlas.

The limited, muted colours and irregular pixel clusters suit the medieval
screenshots, but neither the mesh nor the texture is an extracted original.
The atlas uses the same 64-wide palette and UV conventions as retail .3O.
"""
import math
import random


def build_tree(palette):
    rng = random.Random(1997)
    def nearest(rgb):
        # 0 and 255 are transparent to the world model renderer.
        return min(range(1, 255), key=lambda i: sum((palette[i][j]-rgb[j])**2 for j in range(3)))

    # Two 64x64 tiles: longitudinal bark and dappled, clustered foliage.
    atlas = bytearray(64 * 128)
    for y in range(64):
        for x in range(64):
            ridge = (x * 13 + (y // 9) * 3 + ((x + y // 16) % 5)) % 19
            n = rng.randrange(-9, 10)
            light = -24 if ridge < 3 else 12 if ridge < 7 else 0
            if (x + y * 3) % 47 < 3: light -= 14
            atlas[y * 64 + x] = nearest((91+light+n, 62+light*3//4+n, 36+light//2+n//2))
    # Layer broad, non-repeating shadow/light patches, then small leaf flecks.
    clusters = [(rng.randrange(64), rng.randrange(64), rng.randrange(3, 10), rng.randrange(-25, 27)) for _ in range(50)]
    for y in range(64):
        for x in range(64):
            shade = 0
            for cx, cy, radius, strength in clusters:
                dx=min(abs(x-cx), 64-abs(x-cx)); dy=min(abs(y-cy), 64-abs(y-cy))
                if dx*dx+dy*dy < radius*radius: shade += strength
            shade = max(-32, min(32, shade)) + rng.randrange(-8, 9)
            atlas[(64+y)*64+x] = nearest((51+shade*2//3, 78+shade, 37+shade//2))

    verts, tris = [], []
    def triangle(a, b, c, color, uv):
        tris.append((a,b,c,64,1,(0,0,127),color,[color]*3,uv))
    def ring(z, radius, count=6):
        start=len(verts)
        for i in range(count):
            a=2*math.pi*i/count
            verts.append((int(radius*math.cos(a)),int(radius*math.sin(a)),z))
        return start
    def tier(bottom, middle, top, radius):
        base=ring(bottom, int(radius*.45)); mid=ring(middle,radius)
        peak=len(verts); verts.append((0,0,top))
        colors=[(46,86,39),(54,101,43),(65,111,47),(45,90,35),(65,105,40),(51,95,36)]
        for i in range(6):
            j=(i+1)%6; col=colors[i]
            triangle(base+i,mid+j,mid+i,col,(0,63,0,64,96,96))
            triangle(base+i,base+j,mid+j,col,(0,63,63,64,64,96))
            triangle(mid+i,mid+j,peak,col,(0,63,32,96,96,127))
    bottom=ring(0,220); top=ring(1800,180)
    for i in range(6):
        j=(i+1)%6; color=(91+i*3,61+i*2,32)
        triangle(bottom+i,bottom+j,top+j,color,(0,63,63,63,63,0))
        triangle(bottom+i,top+j,top+i,color,(0,63,0,63,0,0))
    tier(1400,2200,3200,900)
    tier(2250,2950,3950,760)
    tier(3100,3650,4500,530)
    return len(verts), tris, [verts], [], bytes(atlas), 128
