#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Render original artwork with CairoSVG (development tool, not a build dependency)."""
import io
from pathlib import Path

import cairosvg
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]


def render():
    wallpaper = ROOT / 'app/src/fdroid/res/drawable-nodpi/mikasa_wallpaper.png'
    wallpaper.parent.mkdir(parents=True, exist_ok=True)
    cairosvg.svg2png(url=str(ROOT / 'artwork/fdroid-wallpaper.svg'), write_to=str(wallpaper))

    svg = (ROOT / 'artwork/mikasa-logo.svg').read_text().replace('stroke="currentColor"', 'stroke="#ffffff"')
    image = Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.encode(), output_width=360, output_height=360))).convert('RGBA')
    icon = Image.new('RGBA', (512, 512), '#120d12')
    icon.alpha_composite(image, (76, 76))
    store = ROOT / 'fastlane/metadata/android/en-US/images/icon.png'
    store.parent.mkdir(parents=True, exist_ok=True)
    icon.convert('RGB').save(store)


if __name__ == '__main__':
    render()
