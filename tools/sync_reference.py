#!/usr/bin/env python3
"""Import the published artwork, metadata and design tokens, never executable web UI."""
import base64
import hashlib
import json
import re
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from vector_paths import normalize_path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'app/src/main/res'
ASSETS = ROOT / 'app/src/main/assets'
for d in [RES / 'drawable', RES / 'drawable-nodpi', RES / 'font', ASSETS, ROOT / 'docs/reference']:
    d.mkdir(parents=True, exist_ok=True)
local = ROOT / 'web_ref/index.html'
html = local.read_text() if local.exists() else urllib.request.urlopen('https://nopvi.github.io/rootfs/').read().decode()
images = re.findall(r'data:image/(\w+);base64,([A-Za-z0-9+/=]+)', html)
(RES / 'drawable-nodpi/mikasa_logo.png').write_bytes(base64.b64decode(images[0][1]))
wall = re.search(r'background-image:\s*url\("data:image/(\w+);base64,([A-Za-z0-9+/=]+)', html)
ext = 'jpg' if wall[1] in ['jpeg', 'jpg'] else wall[1]
(RES / f'drawable-nodpi/mikasa_wallpaper.{ext}').write_bytes(base64.b64decode(wall[2]))
manifest = json.loads(re.search(r'const EMBEDDED_MANIFEST = (.*?);\s*\n', html)[1])
(ASSETS / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n')
svgs = json.loads(re.search(r'const DISTRO_SVGS = (.*?);\s*\n', html)[1])
def vector(svg, name):
    node = ET.fromstring(svg)
    view = node.attrib.get('viewBox', '0 0 24 24').split()
    paths = []
    for p in node.iter():
        if p.tag.endswith('path'):
            color = p.attrib.get('fill', node.attrib.get('fill', 'currentColor'))
            color = '#FFFFFFFF' if color == 'currentColor' else color
            paths.append(f'    <path android:fillColor="{color}" android:pathData="{normalize_path(p.attrib["d"])}" />')
    assert paths, name
    (RES / f'drawable/ic_{name}.xml').write_text(
        '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" '
        f'android:viewportWidth="{view[2]}" android:viewportHeight="{view[3]}">\n' + '\n'.join(paths) + '\n</vector>\n')
for name, svg in svgs.items():
    vector(svg, name)
telegram = re.search(r'(<svg[^>]*viewBox="0 0 24 24"[^>]*>.*?</svg>)', html)[1]
vector(telegram, 'telegram')
metas = {}
block = re.search(r'const DISTRO_META = \{(.*?)\n    \};', html, re.S)[1]
for name, content in re.findall(r"'([^']+)':\s*\{(.*?)\}", block):
    metas[name] = dict(re.findall(r"(\w+):\s*'([^']*)'", content))
(ASSETS / 'distro_meta.json').write_text(json.dumps(metas, indent=2) + '\n')
css = re.search(r'<style>(.*?)</style>', html, re.S)[1]
css = re.sub(r'data:image/[^;]+;base64,[A-Za-z0-9+/=]+', 'mikasa_wallpaper', css)
(ROOT / 'docs/reference/design.css').write_text('\n'.join(line.rstrip() for line in css.strip().splitlines()) + '\n')
(ROOT / 'docs/reference/source.json').write_text(json.dumps({
    'url': 'https://nopvi.github.io/rootfs/', 'sha256': hashlib.sha256(html.encode()).hexdigest(),
    'release': manifest['release_tag'], 'font_stack': ['SF Pro Display', 'SF Pro Text', 'Inter', 'Segoe UI', 'Roboto'],
    'wallpaper_position': 'center 18%', 'distro_icons': list(svgs),
}, indent=2) + '\n')
print(f'Imported {len(svgs)} vectors, {len(manifest["distros"])} distributions, logo and wallpaper')
