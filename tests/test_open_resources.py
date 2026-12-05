#!/usr/bin/env python3
"""Validate editable level source and exact JSON-to-runtime model round trip."""
import subprocess, tempfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]
assert (root/'res/open/levels/levels.json').read_bytes() == (root/'tools/campaign/levels.json').read_bytes()
with tempfile.TemporaryDirectory(prefix='chasm-model-roundtrip-') as tmp:
    output=Path(tmp)/'models.bin'
    subprocess.run(['python3',str(root/'res/open/tools/models_json.py'),'import',str(root/'res/open/models/models.json'),str(output)],check=True)
    assert output.read_bytes() == (root/'res/models.bin').read_bytes(), 'model JSON must reproduce packaged pack'
    palette=Path(tmp)/'pal.bin'
    subprocess.run(['python3',str(root/'res/open/tools/palette_txt.py'),'import',str(root/'res/open/palette.txt'),str(palette)],check=True)
    assert palette.read_bytes() == (root/'res/pal.bin').read_bytes(), 'palette text must reproduce packaged palette'
print('Editable level data, model JSON and palette text round trips OK')
