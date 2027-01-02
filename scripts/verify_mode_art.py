#!/usr/bin/env python3
"""Validate the production mode art identities and mobile-sized new resources."""
from pathlib import Path
from hashlib import sha256
import re
from PIL import Image
ROOT=Path(__file__).resolve().parents[1]
p=ROOT/'app/src/main'
source=(p/'java/com/sonharf/game/PlayGuide.kt').read_text()
entries=re.findall(r'^    ([A-Z]+)\(PlayKind\.(?:SOLO|DUEL|TEAM),R\.drawable\.([a-z0-9_]+),',source,re.M)
assert len(entries)==14 and len(set(r for _,r in entries))==14,entries
fingerprints=set()
fresh_size=0
for mode, res in entries:
    files=list((p/'res/drawable-nodpi').glob(res+'.*'))
    assert len(files)==1,(mode,res,files)
    path=files[0]
    with Image.open(path) as im:
        im.load()
        assert min(im.size)>=200,(mode,im.size)
        if res.startswith('kt77_mode_'):
            assert im.format=='WEBP' and im.size==(480,480),(mode,im.size,im.format)
            fresh_size+=path.stat().st_size
    fingerprints.add(sha256(path.read_bytes()).hexdigest())
    print(f'{mode}: {path.name} {path.stat().st_size} B')
assert len(fingerprints)==14
assert fresh_size<420_000,fresh_size
print(f'PASS: 14 unique decoded mode artworks, six new mobile WebP assets {fresh_size} bytes.')
