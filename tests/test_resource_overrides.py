#!/usr/bin/env python3
"""Modify a copy of the built JAR and confirm edited PNGs actually drive rendering."""
import os, struct, subprocess, tempfile, zipfile, zlib
from pathlib import Path
root=Path(__file__).resolve().parents[1]
jar=root/'releases/ChasmTheRift.jar'
boot='/tmp/LLM-J2ME-SUITE/uei/'
cp=':'.join('/tmp/LLM-J2ME-SUITE/uei/'+x for x in ('cldc11.jar','midp21.jar','nokiaui.jar','jsr135.jar'))
def png(w,h,kind):
    def chunk(t,d):return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d)&0xffffffff)
    rows=[]
    for y in range(h):
        row=bytearray([0])
        for x in range(w):
            if kind=='model':
                c=0x04de33 if (x==0 and y==0) else ((y*w+x)*123457)&0xffffff
                row.extend(((c>>16)&255,(c>>8)&255,c&255,255))
            elif kind=='weapon':row.extend((255,0,0,128))
            elif kind=='hud':row.extend((18,52,239,255))
            else:row.extend((0,255,0,255))
        rows.append(row)
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(rows)))+chunk(b'IEND',b'')
changes={'weapon_sprites/0/0_0_0.png':'weapon','open/graphics/effects/blood.png':'blood',
         'open/graphics/hud/armor.png':'hud','open/textures/models/model_00.png':'model'}
with tempfile.TemporaryDirectory(prefix='chasm-png-edit-') as temp:
    patched=Path(temp)/'patched.jar'
    with zipfile.ZipFile(jar) as src,zipfile.ZipFile(patched,'w',zipfile.ZIP_DEFLATED) as out:
        names=src.namelist()
        assert not any(n.startswith('weapon_sprites/') and n.endswith('.bin') for n in names)
        for info in src.infolist():
            data=src.read(info.filename)
            if info.filename in changes:
                assert data[:8]==b'\x89PNG\r\n\x1a\n'
                w,h=struct.unpack_from('>II',data,16);data=png(w,h,changes[info.filename])
            out.writestr(info.filename,data)
    subprocess.run(['/tmp/jdk8/bin/java','-cp',f'/tmp/chasm_tests:{patched}:{cp}','chasm.ResourceOverrideProbe'],check=True,timeout=120)
print('Editable PNG JAR override integration test passed')
