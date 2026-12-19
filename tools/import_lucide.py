#!/usr/bin/env python3
"""Convert the reference's pinned Lucide icons to Android paths."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.request import urlopen
import xml.etree.ElementTree as ET
from vector_paths import normalize_path, points_path, rectangle_path

root = Path(__file__).resolve().parents[1]
icons = 'sun moon menu github download link refresh-cw shield-check copy x search layout-grid list package terminal monitor keyboard clipboard plus settings house info circle image layers wrench cpu globe arrow-up-right hand-heart send'.split()
def convert(name):
    data = urlopen(f'https://cdn.jsdelivr.net/npm/lucide-static@0.460.0/icons/{name}.svg').read()
    svg = ET.fromstring(data)
    paths = []
    for node in svg:
        tag = node.tag.rsplit('}', 1)[-1]
        a = node.attrib
        path = None
        if tag == 'path': path = a['d']
        elif tag == 'line': path = f'M{a["x1"]},{a["y1"]} L{a["x2"]},{a["y2"]}'
        elif tag in ('polyline', 'polygon'):
            path = points_path(a['points'], tag == 'polygon')
        elif tag == 'circle':
            cx,cy,r = (float(a[k]) for k in ['cx','cy','r'])
            path = f'M{cx-r},{cy} a{r},{r} 0,1,0 {2*r},0 a{r},{r} 0,1,0 {-2*r},0'
        elif tag == 'rect':
            path = rectangle_path(a)
        if path:
            path = normalize_path(path)
            paths.append(f'    <path android:pathData="{path}" android:fillColor="#00000000" android:strokeColor="#FFFFFFFF" android:strokeWidth="2" android:strokeLineCap="round" android:strokeLineJoin="round" />')
    assert paths, name
    out = '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n' + '\n'.join(paths) + '\n</vector>\n'
    (root / f'app/src/main/res/drawable/ic_{name.replace("-", "_")}.xml').write_text(out)
with ThreadPoolExecutor(max_workers=8) as executor:
    list(executor.map(convert, icons))
(root / 'third_party/Lucide-LICENSE').write_bytes(urlopen('https://cdn.jsdelivr.net/npm/lucide-static@0.460.0/LICENSE').read())
print(f'Imported {len(icons)} Lucide vectors')
