#!/usr/bin/env python3
"""Export/import the J2ME model pack as editable JSON (Python 3 only).

Usage: python models_json.py export models.bin models.json
       python models_json.py import models.json models.bin
The PNG atlases are independent, live-editable assets. Base64 indices in JSON
only reproduce the binary pack's legacy fallback and can normally be ignored.
"""
import base64, json, struct, sys
from pathlib import Path
TRI = struct.Struct('>BBBBBbbb15B3H')

def read_mesh(data, pos):
    vc, tc, fc, th = struct.unpack_from('>HHHH', data, pos); pos += 8
    tex = data[pos:pos + th * 64]; pos += th * 64
    triangles = []
    for _ in range(tc):
        r = TRI.unpack_from(data, pos); pos += TRI.size
        triangles.append({'vertices':r[0:3], 'group':r[3], 'flags':r[4], 'normal':r[5:8],
                          'flat_rgb':r[8:11], 'vertex_rgb':r[11:20], 'u':r[20:23], 'v':r[23:26]})
    frames = []
    for _ in range(fc):
        vals = struct.unpack_from('>' + 'h' * (3 * vc), data, pos); pos += 6 * vc
        frames.append([list(vals[k:k+3]) for k in range(0, len(vals), 3)])
    return {'atlas_height':th, 'fallback_indices_base64':base64.b64encode(tex).decode('ascii'),
            'triangles':triangles, 'frames':frames, 'vertex_count':vc}, pos

def export_models(src, dst):
    data=src.read_bytes(); count=struct.unpack_from('>H',data,0)[0]; pos=2; models=[]
    for i in range(count):
        m,pos=read_mesh(data,pos); n=data[pos]; pos+=1; m['id']=i; m['submodels']=[]
        for j in range(n):
            sub,pos=read_mesh(data,pos); m['submodels'].append(sub)
        models.append(m)
    if pos != len(data): raise ValueError('trailing bytes')
    dst.write_text(json.dumps({'format':'Chasm model pack 1', 'models':models}, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')

def write_mesh(m):
    vc=m['vertex_count']; tris=m['triangles']; frames=m['frames']; th=m['atlas_height']
    if not (0 <= vc <= 256 and len(tris) <= 65535 and len(frames) <= 65535 and 0 <= th <= 65535): raise ValueError('mesh limits')
    texture=base64.b64decode(m['fallback_indices_base64'],validate=True)
    if len(texture)!=64*th: raise ValueError('atlas size')
    out=bytearray(struct.pack('>HHHH',vc,len(tris),len(frames),th));out.extend(texture)
    for t in tris:
        v=t['vertices']; normal=t['normal']; flat=t['flat_rgb']; colors=t['vertex_rgb']; u=t['u']; vv=t['v']
        if len(v)!=3 or any(i < 0 or i >= vc for i in v) or len(normal)!=3 or len(flat)!=3 or len(colors)!=9 or len(u)!=3 or len(vv)!=3: raise ValueError('invalid triangle')
        out.extend(TRI.pack(*(v + [t['group'], t['flags']] + normal + flat + colors + u + vv)))
    for frame in frames:
        if len(frame)!=vc or any(len(v)!=3 for v in frame): raise ValueError('invalid frame')
        for xyz in frame: out.extend(struct.pack('>hhh',*xyz))
    return out

def import_models(src,dst):
    doc=json.loads(src.read_text(encoding='utf-8')); models=doc['models']; out=bytearray(struct.pack('>H',len(models)))
    for i,m in enumerate(models):
        if m['id'] != i or len(m['submodels'])>255: raise ValueError('model IDs/submodels')
        out.extend(write_mesh(m));out.append(len(m['submodels']))
        for sub in m['submodels']: out.extend(write_mesh(sub))
    dst.write_bytes(out)

if __name__=='__main__':
    if len(sys.argv)!=4 or sys.argv[1] not in ('export','import'): raise SystemExit(__doc__)
    (export_models if sys.argv[1]=='export' else import_models)(Path(sys.argv[2]),Path(sys.argv[3]))
