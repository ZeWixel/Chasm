"""A compact, untextured low-poly temperate tree for outdoor medieval yards.

Vertices use the same original-model coordinate convention as extract_3o_world_model.
It is an authored fallback: the available archive's tree prop is a palm.
"""
import math

def build_tree():
    verts, tris = [], []
    def triangle(a,b,c,color):
        tris.append((a,b,c,64,1,(0,0,127),color,[color]*3,(0,0,0,0,0,0)))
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
            triangle(base+i,mid+j,mid+i,col); triangle(base+i,base+j,mid+j,col)
            triangle(mid+i,mid+j,peak,col)
    bottom=ring(0,220); top=ring(1800,180)
    for i in range(6):
        j=(i+1)%6; color=(91+i*3,61+i*2,32)
        triangle(bottom+i,bottom+j,top+j,color); triangle(bottom+i,top+j,top+i,color)
    tier(1400,2200,3200,900)
    tier(2250,2950,3950,760)
    tier(3100,3650,4500,530)
    return len(verts), tris, [verts], [], b'', 0
