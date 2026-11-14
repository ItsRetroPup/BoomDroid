#!/usr/bin/env python3
"""
Makes the app icon's letters: app/src/main/res/drawable/ic_launcher_foreground.xml and
ic_launcher_monochrome.xml, "BD" drawn in New Rocker (the logo font, res/font/new_rocker.ttf).

How: a font stores each letter as an outline made of lines and curves. fontTools reads those
outlines and an "SVG path pen" writes them out as path text ("M10,20 L30,40 Q..."), which is
exactly what an Android vector drawable's pathData wants. So the icon is real vector art that
stays sharp at every size, and nobody has to draw the letters by hand.

    pip install fonttools
    python3 tools/make_icon.py
"""
from pathlib import Path

from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parent.parent
FONT = ROOT / "app/src/main/res/font/new_rocker.ttf"
OUT = ROOT / "app/src/main/res/drawable"

TEXT = "BD"
CANVAS = 108   # adaptive icons are 108 x 108 dp...
SAFE = 60      # ...but only the middle 66 are always visible, so the letters fit in 60

font = TTFont(FONT)
glyphs = font.getGlyphSet()
cmap = font.getBestCmap()
names = [cmap[ord(c)] for c in TEXT]

# Measure: total width of the letters (side by side) and their height above the baseline.
x = 0
lo_x = lo_y = float("inf")
hi_x = hi_y = float("-inf")
for n in names:
    bp = BoundsPen(glyphs)
    glyphs[n].draw(TransformPen(bp, (1, 0, 0, 1, x, 0)))
    if bp.bounds:
        a, b, c, d = bp.bounds
        lo_x, lo_y, hi_x, hi_y = min(lo_x, a), min(lo_y, b), max(hi_x, c), max(hi_y, d)
    x += glyphs[n].width

width, height = hi_x - lo_x, hi_y - lo_y
scale = SAFE / max(width, height)
# Font units go UP from the baseline; screen units go DOWN. So flip y (the -scale) and centre.
off_x = (CANVAS - width * scale) / 2 - lo_x * scale
off_y = (CANVAS + height * scale) / 2 + lo_y * scale

pen = SVGPathPen(glyphs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
x = 0
for n in names:
    glyphs[n].draw(TransformPen(pen, (scale, 0, 0, -scale, off_x + x * scale, off_y)))
    x += glyphs[n].width
path = pen.getCommands()

top = (CANVAS - height * scale) / 2
bottom = (CANVAS + height * scale) / 2

HEADER = """<?xml version="1.0" encoding="utf-8"?>
<!-- Made by tools/make_icon.py from the New Rocker font (SIL Open Font License). Run it again
     instead of editing this by hand. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
"""

# The coloured icon: a dark outline behind, then the letters filled with a fire gradient
# (yellow at the top, BoomDroid orange, dark red at the bottom), like the logo in the app.
(OUT / "ic_launcher_foreground.xml").write_text(HEADER + f"""    <!-- A dark outline behind the letters so they stand out. -->
    <path
        android:strokeColor="#FF3C0A05"
        android:strokeWidth="3"
        android:strokeLineJoin="round"
        android:fillColor="#FF3C0A05"
        android:pathData="{path}" />
    <path android:pathData="{path}">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="54" android:startY="{top:.1f}"
                android:endX="54" android:endY="{bottom:.1f}">
                <item android:offset="0" android:color="#FFFFE066" />
                <item android:offset="0.5" android:color="#FFFF6A1A" />
                <item android:offset="1" android:color="#FF961408" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
""")

# Themed icons (Android 13+) tint a one-colour version to match the wallpaper.
(OUT / "ic_launcher_monochrome.xml").write_text(HEADER + f"""    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{path}" />
</vector>
""")
print("wrote icon,", len(path), "characters of path data")
