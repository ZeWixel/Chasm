"""Pack large legacy 64-wide model atlases at half resolution.

The high bit of the stored height flags a 32-wide atlas. UVs and detached
limbs are halved with the atlas. The transformation is idempotent; small and
already-packed atlases are kept byte-for-byte. An odd final row is retained.
"""
import struct

HALF_WIDTH_FLAG = 0x8000


def reduce_pack(data):
    count, = struct.unpack_from('>H', data, 0)
    out = bytearray(data[:2])
    pos = 2

    def mesh(pos, inherited_half=False):
        start = pos
        vc, tc, fc, raw_h = struct.unpack_from('>HHHH', data, pos)
        pos += 8
        h = raw_h & 0x7fff
        already_half = bool(raw_h & HALF_WIDTH_FLAG)
        width = 32 if already_half else 64
        end = pos + width * h
        tex = data[pos:end]; pos = end
        if len(tex) != width * h: raise ValueError('truncated atlas')
        triangles = bytearray(data[pos:pos + 29 * tc]); pos += 29 * tc
        frames = data[pos:pos + 6 * vc * fc]; pos += 6 * vc * fc
        if len(triangles) != 29 * tc or len(frames) != 6 * vc * fc:
            raise ValueError('truncated mesh')
        reduce = h > 256 and not already_half
        scale_uv = reduce or (h == 0 and inherited_half)
        if reduce:
            new_h = (h + 1) // 2
            tex = bytes(tex[y*2*64 + x*2] for y in range(new_h) for x in range(32))
            raw_h = HALF_WIDTH_FLAG | new_h
        if scale_uv:
            for t in range(tc):
                off=t*29
                for k in range(3): triangles[off+20+k] //= 2
                for k in range(3):
                    v,=struct.unpack_from('>H', triangles, off+23+2*k)
                    struct.pack_into('>H', triangles, off+23+2*k,v//2)
        result=struct.pack('>HHHH',vc,tc,fc,raw_h)+tex+triangles+frames
        return pos, result, reduce

    for _ in range(count):
        pos, record, reduced = mesh(pos)
        out.extend(record)
        subcount=data[pos]; pos+=1; out.append(subcount)
        for _ in range(subcount):
            pos, record, _ = mesh(pos, reduced)
            out.extend(record)
    if pos != len(data): raise ValueError('trailing model data')
    return bytes(out)
