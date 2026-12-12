#!/usr/bin/env python3
"""Convert the legacy palette between pal.bin and one RRGGBB hex colour per line."""
import sys
from pathlib import Path
if len(sys.argv) != 4 or sys.argv[1] not in ('import', 'export'):
    raise SystemExit('Usage: palette_txt.py import palette.txt pal.bin | export pal.bin palette.txt')
mode, source, dest = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3])
if mode == 'export':
    raw=source.read_bytes()
    if len(raw)!=768: raise SystemExit('pal.bin must contain 768 bytes')
    dest.write_text(''.join('%02X%02X%02X\n'%tuple(raw[i:i+3]) for i in range(0,768,3)),encoding='ascii')
else:
    lines=[line.strip() for line in source.read_text(encoding='ascii').splitlines() if line.strip() and not line.lstrip().startswith('#')]
    if len(lines)!=256 or any(len(line)!=6 for line in lines): raise SystemExit('palette needs 256 RRGGBB lines')
    raw=b''.join(bytes.fromhex(line) for line in lines)
    dest.write_bytes(raw)
