"""Pack large legacy 64-wide model atlases at half resolution.

The high bit of the stored height flags a 32-wide atlas. Parent and detached
limb UVs keep their original precision to avoid rounding seams. The transform
is idempotent; small and already-packed atlases are unchanged. An odd final
row is retained.
"""
import struct

HALF_WIDTH_FLAG = 0x8000


def reduce_pack(data, preserve_ids=()):
    count, = struct.unpack_from('>H', data, 0)
    out = bytearray(data[:2])
    pos = 2

    def mesh(pos, preserve=False):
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
        reduce = h > 256 and not already_half and not preserve
        if reduce:
            new_h = (h + 1) // 2
            # Keep fully transparent blocks transparent. For partially covered
            # blocks prefer an opaque sample to stop holes along UV island edges.
            pixels=[]
            for y in range(new_h):
                for x in range(32):
                    block=[tex[sy*64+sx] for sy in range(y*2,min(h,y*2+2)) for sx in (x*2,x*2+1)]
                    opaque=[c for c in block if c not in (0,255)]
                    pixels.append(opaque[0] if len(opaque)*2 >= len(block) and opaque else block[0])
            tex=bytes(pixels)
            raw_h = HALF_WIDTH_FLAG | new_h
        result=struct.pack('>HHHH',vc,tc,fc,raw_h)+tex+triangles+frames
        return pos, result, reduce

    for model_id in range(count):
        pos, record, _ = mesh(pos, model_id in preserve_ids)
        out.extend(record)
        subcount=data[pos]; pos+=1; out.append(subcount)
        for _ in range(subcount):
            pos, record, _ = mesh(pos)
            out.extend(record)
    if pos != len(data): raise ValueError('trailing model data')
    return bytes(out)
